# Gastronomica Studio 0.3.0-alpha · Windows x86-64

Keep earlier versions and experiments in their own folders. Extract the complete archive before opening Studio. Java is included. Leave room for the application, a Java heap of up to 1 GiB, native and graphics memory, and separate working space for exports.

Compare the **complete** SHA-256 of your archive with its line in the release file `SHA256SUMS`. Stop on any mismatch. Respect operating system warnings and administrator policies. If launch is blocked, leave protections enabled and record the version, operating system and message.

## Open on Windows x86-64

Use a 64-bit Windows desktop. Testing included Windows 11. The command launcher is unsigned.

1. In PowerShell, from the download folder, check the archive.

```powershell
Get-FileHash -Algorithm SHA256 -LiteralPath .\Gastronomica-Studio-0.3.0-alpha-windows-x86_64.zip
```

2. Choose **Extract All**. Use a short, new local path without semicolons. Keep the runtime and libraries beside the launcher. To verify the extracted files, open PowerShell in the folder containing **Studio.cmd**.

```powershell
Get-Content -LiteralPath .\SHA256SUMS | ForEach-Object {
    $expected, $relative = $_ -split '  ', 2
    if ((Get-FileHash -LiteralPath $relative -Algorithm SHA256 -ErrorAction Stop).Hash -ne $expected) {
        throw "Mismatch in $relative"
    }
}
```

3. Open **Studio.cmd**. Windows uses software graphics, including the Kitchen and Detail camera environments. Use visible controls if a shortcut shows a Mac key.

For an optional replay check in the same PowerShell window, run

```powershell
.\Studio.cmd --verify-pan Examples\Direct.pan
```

## Try the frying pan

Choose **Frying pan**, wait for **Ready** and press **Play**. Follow [Start.md](Start.md) to compare what happens after the simulated heater switches off. [SCOPE.md](SCOPE.md) explains the synthetic materials and scientific limits.

Save copies to a new working folder outside the application. Open trusted projects only. Keep each Director project beside its matching pan histories. Preserve originals when troubleshooting. [QA.md](../linux-arm64/QA.md) describes reproducibility, runtime notices and limitations.
