# ARTHEX v0.4 development checkpoint
Base: feature/ui-ux-refresh, v0.3.2 build 9. This is a development branch, not a signed production release.

## Implemented in this checkpoint
- Android Historical Replay screen: Storage Access Framework import of chronological option quote CSV or underlying candle CSV. No broad storage permission.
- Historical quote replay: one lot, single position; fixed daily INR 20,000 allocation and INR 6,000 planned stop risk ceiling, existing 35% stop and 20% target model, INR 200 modeled round-trip costs. Verified-in-input flags and trigger are required, not independently attested by this importer. No same-instant re-entry. Entries use observed ask, exits use observed bid; missing exits are unresolved and block future entries.
- Underlying-only scanner replay: existing CE/PE signal math, prior completed daily bars, completed 5-minute bars, prospective evaluation on next contiguous bar, optional pre-specified holdout start. No option return claims or automated optimization.
- Results: net closed P&L, wins, expectancy, realized drawdown, profit factor, daily returns. No actual results without data.
- Ledger v2 migration preserves old rows and adds quote timestamps, last observed bid, unresolved status and cumulative realized P&L. Historical quote timestamps stay null rather than being inferred.
- Local paper report sharing and authenticated, read-only bridge tools paper_status and research_snapshot. The latter returns limited display-only results, not live quotes. No tokens or account data.
- Corporate action viewer based on the existing provider response; no invented earnings dates.
- Full universe quote/technical coverage and current timestamps required before new automatic entries. Broker rate-limit cooldown respects Retry-After. Transfer-encoded HTTP requests are refused.
- End-of-session notification summarizes recorded closed trades and unresolved status.

## CSV contracts
Use authorized, independently sourced point-in-time datasets; original data must be retained securely. CSV is unquoted, comma-separated, in ascending observation/availability order. ISO timestamps must contain a UTC offset. Imported source field is a non-empty provenance identifier without commas. No data is fetched automatically by replay.
Option quote header:
```
observed_at,quote_at,session_start,session_end,symbol,contract,expiry,lot,bid,ask,bid_qty,ask_qty,volume,oi,score,triggered,validated,source
```
The session and validated flag must be established independently; do not set them after the fact. Only active NSE_FO contract identifiers, contemporaneous bid/ask records, explicit lot, and available depth should be imported. Scores are research scores, not probabilities. Current daily deadline is 14:55 or five minutes before verified session end, whichever is earlier. No fills at or after 15:00. The engine does not reconstruct unobserved stop or target hits.
Candle header:
```
available_at,bar_close_at,symbol,timeframe,open,high,low,close,volume,source
```
timeframe is D or 5m. Daily records require previous completed session bars; five-minute rows must be close-stamped and available within 60 seconds. No later-published news or data revisions should be imported as historical facts. Use the holdout date before inspecting outcomes.

## Remaining external acceptance gates
- Obtain licensed historical option order-book/contract/universe data and run a genuine historical test across NSE equities and NIFTY, BANKNIFTY, FINNIFTY. An imported subset is not full exchange coverage. No fabricated result.
- Measure scanner coverage/latency and validate quote freshness with an authorized Upstox token and official NSE calendar/restrictions on device. If all-universe coverage cannot finish before quotes expire, optimize the pipeline before paper trading; do not bypass validation.
- Connect a trusted authenticated HTTPS bridge and verify scheduled ChatGPT tool access. Phone loopback is not remotely accessible; no public unauthenticated tunnel is created here. No token should be shared in chat or published.
- Earnings calendar requires an independently verified exchange filings/results provider; corporate actions are not a substitute.
- Strategy selection requires point-in-time historical train/holdout data and shadow-mode approval. No production parameter changes.
- Complete dependency vulnerability remediation (including existing NanoHTTPD dependency), scan current dependency graph and validate Android lifecycle, UI, database migration, notification and battery behavior; synthetic smoke tests cannot prove these.
- CI Android build and physical-device/live-market acceptance must pass before any signed or production release. No live-money order capability.

## Release safety
The public main branch was at an older code version; this checkpoint is intentionally based on the newer UI branch. It includes the maintainer-approved MIT license and documentation from main, not an automatic merge into main. Do not invoke inherited v0.3.2 signing workflow from this development branch. The debug CI workflow builds and tests but does not publish a signed release.
