# First-bootstrap inventory fetch audit

**Status: closed-keep — the second fetch is retained; no live measurement was available.**
This document records a source audit and the decision not to remove the second fetch without device measurements and full mapper parity evidence. It is not a performance claim.

## Current path

1. `SyncRepository.bootstrapIfNeeded()` calls `ApiService.bootstrap()` first. The
   `/sync/bootstrap` response contains `products` and `inventory`, and `applyProducts()`
   applies them to the cache.
2. The same method then calls `syncInventory()`, which reaches
   `fetchInventoryItems(emptyMap())` and the cursor-paginated `GET /inventory/items`.
3. If `/inventory/items` returns `403`, `syncInventoryFromInvoiceOptions()` still uses
   `GET /invoices/options` for the seller role. That fallback must remain intact when the
   warehouse/accountant path is optimized.

## Why immediate removal is unsafe

The bootstrap product projection does not include the same nested `brand`, `location`, and
`product` relations as `/inventory/items`; barcode and some placement data are supplied by
other payload fields. Removing the second request without mapper parity coverage could therefore
leave the catalog incomplete. The parity tests added for the typed and `JsonElement` mappers
cover the shared fields, but they do not prove that every bootstrap-only projection is sufficient.

## Measurements required before a removal decision

On a debug install with cleared app data, capture only these non-sensitive log lines:

- `SyncStage bootstrap-payload ...`
- `SyncStage inventory-payload ...`
- `SyncStage bootstrap ...`
- `SyncStage syncOnce ...`
- `SalimvandNet` lines for `/sync/bootstrap` and `/inventory/items`

Record `duration`, `bytes`, `rows`, and `requests` for each stage and compare before/after
figures if the request is removed. The existing log format is:

```text
SyncStage <stage> duration=<ms>ms rows=<n> bytes=<n> requests=<n>
```

No Android SDK, device, or authenticated live session was available in this environment, so no
live numbers were invented. The decision is therefore **closed-keep**: retain the second fetch,
preserve the seller `/invoices/options` fallback, and leave the sync code unchanged. The procedure
above remains the required measurement path before any future removal proposal; no before/after
performance claim is made here.
