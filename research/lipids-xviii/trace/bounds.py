"""Marginal origin bounds for exact directed carrier ledgers, including storage."""
from collections import deque


def check_row(row, n, stock):
    if any(type(j) is not int or not 0 <= j < n or
           type(q) is not int or q <= 0 for j, q in row.items()):
        raise ValueError("bad transfer")
    if sum(row.values()) != stock:
        raise ValueError("carrier imbalance")


def check_inventory(mass, labels):
    if not mass or not labels or any(len(x) != len(mass) for x in labels):
        raise ValueError("missing inventory")
    if any(type(m) is not int or m <= 0 for m in mass):
        raise ValueError("bad capacity")
    if any(type(a) is not int or a < 0 for x in labels for a in x):
        raise ValueError("bad inventory")
    if any(sum(row) != m for row, m in zip(zip(*labels), mass)):
        raise ValueError("inventory closure")


def max_flow(adj, source, sink):
    """Augment shortest paths in an integer residual graph. Mutates graph."""
    total = 0
    while True:
        parent = {source: None}
        todo = deque([source])
        while todo and sink not in parent:
            u = todo.popleft()
            for v, q in adj[u].items():
                if q and v not in parent:
                    parent[v] = u
                    todo.append(v)
        if sink not in parent:
            return total
        path = []
        v = sink
        while v != source:
            path.append((parent[v], v))
            v = parent[v]
        amount = min(adj[u][v] for u, v in path)
        for u, v in path:
            adj[u][v] -= amount
            adj[v][u] = adj[v].get(u, 0) + amount
        total += amount


def bounds(start, labels, history, chosen, targets):
    """Minimum, maximum possible ticks of one origin in the last target set.

    history[t][i] maps every destination to gross (not net) carrier ticks sent
    from cell i on step t. Include retained stock as a self transfer.
    """
    check_inventory(start, labels)
    n = len(start)
    history = list(history)
    if type(chosen) is not int or not 0 <= chosen < len(labels):
        raise ValueError("bad label")
    targets = set(targets)
    if any(type(j) is not int or not 0 <= j < n for j in targets):
        raise ValueError("bad target")

    def maximum(inventory):
        stock = start
        adj = [{j + 1: q for j, q in enumerate(inventory) if q}]
        for rows in history:
            if len(rows) != n:
                raise ValueError("incomplete transfer ledger")
            offset = len(adj) + n
            nxt = [0] * n
            for row, m in zip(rows, stock):
                check_row(row, n, m)
                adj.append({offset + j: q for j, q in row.items()})
                for j, q in row.items():
                    nxt[j] += q
            stock = nxt
        sink = len(adj) + n
        adj.extend({sink: m} if j in targets and m else {}
                   for j, m in enumerate(stock))
        adj.append({})
        return sum(stock[j] for j in targets), max_flow(adj, 0, sink)

    # Each optimum is individually feasible. Joint optima need not be.
    target_total, upper = maximum(labels[chosen])
    _, other = maximum([m-a for m, a in zip(start, labels[chosen])])
    return target_total - other, upper
