# Merchant challenge SDK

Added issue and one-time verify/consume operations around the existing V4 request hash and signed receipt verifier. Calls use authenticated caller inputs and a private SQLite store. Tests use signed synthetic V4 archives for cross-tenant access, wrong request or signer, expired nonce, simultaneous replay and sticky consumption. The verifier's generic freshness field remains NOT_CHECKED. Local suite passed 146, with the actual C2PA fixture test scheduled on hosted CI. Merchant enrollment, actual capture binding and trusted device evidence remain integration gates.
