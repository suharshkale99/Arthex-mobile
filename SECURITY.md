# Security policy

Report suspected vulnerabilities privately using GitHub private vulnerability reporting if enabled, or contact the maintainer through GitHub without publishing exploit details or credentials. Do not open a public issue containing secrets.

Never commit broker tokens, API secrets, signing keys or personal trading data. If a credential is exposed, revoke or rotate it immediately; deleting a file does not remove it from Git history. Use authorized test accounts and mock data. Treat development builds as experimental and do not expose the local bridge directly to the internet.

No security audit or production-readiness certification is implied by this policy.

