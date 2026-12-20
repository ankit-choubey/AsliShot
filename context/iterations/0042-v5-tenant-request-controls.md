# V5 tenant request controls

Baseline 0702c9e. Added opt-in SQLite request reservation, replay, tenant isolation and rate limit for the WSGI inspection host, and idempotency header for the Python SDK transport. No real tokens, server, device or third-party requests used. Tests exercise persistence across store instances, conflicts, concurrent retries without a second provider call, separate tenant budgets and window expiry. Local suite 144 passed with RuntimeWarning treated as error. Deployment requires a tenant issuer, upstream, supervised TLS host and protected retention.
