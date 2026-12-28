"""Serve one local study and a bounded outlet intervention on IPv4 loopback."""
import argparse
import hashlib
from http.server import BaseHTTPRequestHandler, HTTPServer
import json
import os
from pathlib import Path
import re
import stat
import subprocess
import webbrowser
import zlib

MIB = 1024**2


def require_local(path, directory=False):
    status = path.lstat()
    check = stat.S_ISDIR if directory else stat.S_ISREG
    if not check(status.st_mode) or getattr(status, 'st_file_attributes', 0) & stat.FILE_ATTRIBUTE_REPARSE_POINT:
        raise ValueError('Unexpected file type or link in local study')
    return status.st_size


def regular(path, limit):
    size = require_local(path)
    if size > limit:
        raise ValueError('Oversize study file')
    with path.open('rb') as stream:
        data = stream.read(limit + 1)
    if len(data) != size:
        raise ValueError('Input changed while reading')
    return data


def inventory(root):
    # Never interpret a path supplied by a manifest or a browser.
    expected = {'Inspector.html': 32*MIB, 'moving.json.gz': 10*MIB}
    for tree in ['Parent', 'Classes', 'Classes/org', 'Classes/org/gastronomica']:
        require_local(root / tree, directory=True)
    for s in range(0, 10801, 300):
        require_local(root / 'Parent' / str(s), directory=True)
        expected[f'Parent/{s}/carrier.bin'] = 100_000
        expected[f'Parent/{s}/affine.vi'] = 512
    for name in ['RunV', 'Coupled', 'AffineBed', 'SeriesVI', 'ForkVI']:
        expected['Classes/' + name + '.class'] = MIB
    for name in ['SharedPores', 'SharedPores$Path', 'SharedPores$Support', 'SharedPores$Store',
                 'AffineSupport', 'AffineSupport$Solution']:
        expected['Classes/org/gastronomica/' + name + '.class'] = MIB
    return {name: hashlib.sha256(regular(root / name, cap)).hexdigest() for name, cap in expected.items()}


def java_tool(name):
    # Only use a trusted PATH installation. Skip implicit Windows working-directory search.
    for entry in os.get_exec_path():
        if entry and Path(entry).is_absolute():
            path = Path(entry) / (name + '.exe' if os.name == 'nt' else name)
            if path.is_file() and os.access(path, os.X_OK):
                return str(path)
    raise OSError('Put the JDK 21 bin directory on PATH')


def java(root, args, output=subprocess.PIPE):
    command = [java_tool('java'), '-Xmx192m', '-XX:-UsePerfData', '-Djava.awt.headless=true',
               '-cp', 'Classes', *args]
    return subprocess.run(command, cwd=root, stdin=subprocess.DEVNULL, stdout=output,
                          stderr=subprocess.PIPE, timeout=90, check=True).stdout


def calculate(root, origin, s, percent):
    if type(s) != int or type(percent) != int or s not in range(0, 9000, 300) or percent not in (0, 10, 50, 100):
        raise ValueError('Unsupported outlet setting')
    args = ['ForkVI', 'fork', f'Parent/{s}', str(s), str(percent), '10800']
    suffix = json.loads(java(root, args))
    i = s // 300
    if len(suffix) != 37 - i or suffix[0] != origin[i] or (percent == 100 and suffix != origin[i:]):
        raise ValueError('Incompatible checkpoint')
    return dict(id=f'fork_{s}_{percent}', title=f'West {percent}% from {s//60} min', frames=origin[:i]+suffix)


def unique(pairs):
    record = dict(pairs)
    if len(record) != len(pairs):
        raise ValueError('Duplicate key')
    return record


def run(root, launch):
    manifest = json.loads(regular(root / 'inventory.json', 32_768), object_pairs_hook=unique)
    if inventory(root) != manifest:
        raise ValueError('Inconsistent installation. Rebuild from verified source in a new folder.')
    page = regular(root / 'Inspector.html', 32*MIB)
    decoder = zlib.decompressobj(16 + zlib.MAX_WBITS)
    decoded = decoder.decompress(regular(root / 'moving.json.gz', 10*MIB), 12*MIB)
    if not decoder.eof or decoder.unused_data:
        raise ValueError('Invalid Moving data')
    origin = json.loads(decoded)
    java_tool('java')

    class Session(BaseHTTPRequestHandler):
        def setup(self):
            super().setup()
            self.connection.settimeout(5)

        def log_message(self, fmt, *args):
            pass  # Never echo request paths or submitted text to a terminal.

        def reply(self, body=b'{}', status=200, mime='application/json'):
            self.close_connection = True
            self.send_response(status)
            self.send_header('Content-Type', mime)
            self.send_header('Content-Length', str(len(body)))
            self.send_header('Connection', 'close')
            self.send_header('Cache-Control', 'no-store')
            self.send_header('X-Content-Type-Options', 'nosniff')
            self.send_header('Content-Security-Policy', "frame-ancestors 'none'; base-uri 'none'; form-action 'none'")
            self.send_header('Cross-Origin-Resource-Policy', 'same-origin')
            self.send_header('Referrer-Policy', 'no-referrer')
            self.end_headers()
            self.wfile.write(body)

        def route(self, path):
            return (self.request_version in ('HTTP/1.0', 'HTTP/1.1') and self.path == path and
                    self.headers.get_all('Host') == [host] and 'Transfer-Encoding' not in self.headers)

        def do_GET(self):
            if self.route('/favicon.ico') and 'Content-Length' not in self.headers:
                return self.reply(b'', 204)
            if not self.route('/') or 'Content-Length' in self.headers:
                return self.reply(status=404)
            self.reply(page, mime='text/html; charset=utf-8')

        def do_POST(self):
            if (not self.route('/branch') or self.headers.get_all('Origin') != [url]
                    or self.headers.get_all('Content-Type') != ['application/json']):
                return self.reply(status=403)
            lengths = self.headers.get_all('Content-Length', [])
            if len(lengths) != 1 or not re.fullmatch(r'[1-9][0-9]?|100', lengths[0]):
                return self.reply(status=400)
            try:
                size = int(lengths[0])
                data = self.rfile.read(size)
                if len(data) != size:
                    raise ValueError('Incomplete request')
                req = json.loads(data.decode('utf-8'), object_pairs_hook=unique)
                if type(req) is not dict or set(req) != {'s', 'percent'}:
                    raise ValueError('Invalid fields')
                result = calculate(root, origin, req['s'], req['percent'])
                body = json.dumps(result, allow_nan=False, separators=(',', ':')).encode()
            except (ValueError, TypeError):
                return self.reply(b'{"error":"Invalid intervention or incompatible record"}', 400)
            except (OSError, subprocess.SubprocessError):
                return self.reply(b'{"error":"Check local Java and package integrity"}', 500)
            self.reply(body)

    with HTTPServer(('127.0.0.1', 0), Session) as http:
        host = '127.0.0.1:' + str(http.server_port)
        url = 'http://' + host
        print(url, flush=True)
        print('Leave this terminal open for calculations. Press Control-C to stop.', flush=True)
        if launch:
            webbrowser.open_new_tab(url + '/')
        try:
            http.serve_forever()
        except KeyboardInterrupt:
            pass


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--open', action='store_true', help='Open the local URL in a browser')
    run(Path(__file__).resolve().parent, parser.parse_args().open)
