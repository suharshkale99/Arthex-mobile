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

## dev.2 critical scanner remediation
- Replaces per-symbol 31-day minute history requests with one current-session V3 one-minute request, and aggregates complete, session-anchored 3/5/10-minute OHLCV. Partial, missing or duplicate candles cannot be silently filled. Completed prior daily bars are cached in memory for the current IST day only. Same 7-bar minimum required by signal math rather than an unrelated 20-bar gate; earliest 10m confirmation remains 10:25 on a standard 09:15 opening. Special sessions with different starts are intentionally not supported by this scanner; missing coverage blocks entry.
- Full technical coverage precedes expensive options screening. Preliminary ranking uses observed closed candle prices, never executable prices. After company context, up to three eligible finalists are refreshed from fresh minutes and provider quotes; others get explicit deferral. Hard full-universe coverage is unchanged; restricted or missing symbols may still block all entries.
- Gap direction and gap-aligned confirmation are recorded from actual session open and previous completed close. Gap alone cannot place a paper trade. Confirmed retests count alongside breakouts; the 5-minute setup itself must be confirmed. No standalone unvalidated early gap strategy or forced quota.
- No forward timestamps accepted. Entry refresh rejects chased moves and stale finalist technical review. Monitor session checks reused for at most 15 seconds with independent clock/session checks; actual bid still requested per monitoring cycle.
- Existing fixed 35% stop / 20% target is unchanged; idealized pre-cost breakeven win rate is 35/(35+20)=63.64%; real net breakeven is higher with costs and adverse fills. Do not promote a new policy without actual point-in-time out-of-sample evidence.
- Offline regression tests cover aggregation, missing/partial bars, gap provenance, future quotes. Actual provider latency, rates, historical outcome, real device/lifecycle and live feed behavior remain unverified. Upstox current V3 docs: https://upstox.com/developer/api-documentation/v3/get-intra-day-candle-data/ . Historical OHLCV is not historical executable bid/ask; genuine order-book data still required.
- Adds a conservative process-local rolling 30-minute request budget (1800 research calls, 1950 including market quote/session requests) plus existing 250ms spacing and provider Retry-After. This does not measure requests from other apps or survive process restart; actual broker throttling remains authoritative.
- Option quote CSV now also accepts a pre-specified holdout date in Historical Replay. Compares current 35%/20% with illustrative offline hypotheses 25%/25% and 20%/30% using independent development and holdout states, unchanged capital/risk/fee gates and no automatic promotion. These are not recommended live parameters. Empty partitions are flagged; a candidate stream is not a certified all-universe dataset. Synthetic tests exercise split logic only. Real historical data remains mandatory.

## dev.3 — market evidence, diagnostics and signed testing gate
- Private SQLite journal captures fresh exact Upstox V2 bid/ask, depth, volume, open interest, timestamps, lot, expiry and actual accepted entry validation for recorded positions; monitor samples are explicitly non-entry observations. If a field or timestamp is unverified, the row is omitted; capture failure must not interfere with a required exit. Previous positions without journal metadata cannot be reconstructed. Cap 250,000 rows, no deletion or upload. User can choose a private CSV destination in Historical Replay. This is a *selected-position forward audit*, not a complete market dataset. Alternative-policy comparisons on this journal are blocked because position exits censor subsequent observations. Do not redistribute broker data.
- Persistent scanner diagnostics record the most recent 100 completed reports, elapsed duration, quote and technical coverage, provider halts, finalist counts, median and P95. Heartbeat records actual observed screen-off ticks and monitor callback interval; it does not prove uninterrupted operation, and counters describe current service lifetime. No remote telemetry. No historical metrics are fabricated.
- Loopback bridge now requires an explicit localhost Host header and JSON POST content type, and rejects undeclared tool parameters. This intentionally prevents other Host headers or non-JSON clients; no external bridge is authorized. Existing core NanoHTTPD still requires dependency review; the known RouterNanoHTTPD nanolets XSS advisory GHSA-pr5m-4w22-8483 concerns a different artifact/class not used by ARTHEX.
- CI resolves Maven release runtime and debug unit-test dependencies and queries OSV. Actual audit reports are CI artifacts; any runtime advisory or unresolved audit prevents signing. This is not a certification; build-plugin and action advisories, OS/platform, and unknown vulnerabilities are out of scope.
- The separate signed testing workflow uses existing repository signing secrets in a signing-only step, requires the v0.3.2 APK signing certificate to match, verifies package/versionCode and writes SHA256SUMS. It uploads an Actions artifact only (not a public stable/latest release and not an automatic app update). A compatible signed testing APK does not certify live trading quality.
- Still blocked: full historical point-in-time universe, independently sourced past executable options quote data, real-market full coverage and latency, genuine strategy profitability and locked-screen physical-device acceptance. Upstox expired-contract history is OHLC, not executable bid/ask. Do not substitute candles for quote replay. User must run the authenticated device or supply authorized datasets; no token is requested in chat.

- Initial dev.3 signed candidate passed signature continuity, tests and OSV runtime gate (1 resolved release artifact, 42 test artifacts, 0 runtime findings, 8 test advisories affecting Guava, Bouncy Castle and JSON-java). Test-only dependencies raised to Guava 33.7.2-jre, BC 1.85.2 and JSON-java 20260719 based on published patched releases; a fresh test and OSV run is required before describing the remediation as verified.
