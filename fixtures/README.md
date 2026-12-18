# Synthetic and contract fixtures

These contain no actual phone images or customer data. `synthetic-light-session.json` identifies a deliberately synthetic replay; `synthetic-light-expected.json` is the reference output from actual Python execution, with no positive physical conclusion. Python and the hosted Kotlin/OpenCV test generate Y values from `65 + (x*73 + y*151 + (x*y*13)%256)%35`, plus 24 Y codes during ON slots. The full region is split into disjoint left claim and right reference. This proves repeatable measurement and wire parity only.

Use the physical manifest template privately for real recorder exports. It has no measurement rows by design.
