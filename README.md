# ARTHEX Mobile

ARTHEX Mobile is an experimental Android project for read-only Indian market data and paper-trading research. Its goal is to make broker data, research workflows and risk-aware simulations more accessible to developers and learners.

## Project scope

- Upstox market-data integration using a user-provided analytics token.
- Android data bridge for local research workflows.
- Development direction: paper-trade tracking, transparent scanner decisions, risk controls and historical backtesting. Consult the source and release notes for implemented features; roadmap items are not guarantees.

This project is not investment advice, a production trading service or a guarantee of market-data freshness. Do not treat simulated results as real execution.

## Getting started

Use JDK 17, Gradle 8.9 and Android SDK 35 (check the current Gradle configuration). Build using the repository's GitHub Actions workflow or local Android build tools. The original prototype targets Android 8+. Debug builds are for testing only.

Enter your own authorized analytics token only in the installed app. The original bridge binds to 127.0.0.1:8765 and stops after eight hours. Remote access requires a separately authenticated HTTPS tunnel and compatible client; scheduled ChatGPT connector access is unverified. Test local quotes first. Never expose the bridge or credentials publicly. Provider snapshots alone do not establish exchange freshness.

## Development checkpoint

This branch is based on the v0.3.2 UI refresh and contains v0.4 development features: offline historical replay, underlying signal evaluation, paper-ledger improvements, local report sharing and read-only bridge exports. It is not a production release. See [development status and CSV schemas](docs/ROADMAP_STATUS.md).

## Roadmap

Improve scanner transparency, paper-trading validation, historical backtesting, automated tests and documentation. Contributions and reproducible bug reports are welcome.

## Contributing and security

See [CONTRIBUTING.md](CONTRIBUTING.md) and [SECURITY.md](SECURITY.md). Do not share account data, broker credentials or signing keys. Third-party services and market data remain subject to their own terms.

## License

ARTHEX Mobile's original source code is licensed under the [MIT License](LICENSE). Third-party dependencies, assets, broker APIs and market data remain subject to their respective licenses and terms; the MIT License does not grant rights to redistribute third-party market data or credentials.

