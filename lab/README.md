# Reference laboratory

Python 3.12 is the supported interpreter. From the repository root:

```sh
python3.12 -m venv lab/.venv
lab/.venv/bin/python -m pip install -r lab/requirements.lock
cd lab
.venv/bin/python -m pytest -q
```

The lab uses only CPU dependencies. Raw physical recordings and generated runs are private and ignored in Git. Tiny synthetic fixtures verify the math and wire format. Bulk replay and model provisioning use approved remote compute where needed.

Probe a recorder export: from `lab/`, run `.venv/bin/python -m aslishot_lab.cli probe-session /path/to/session`. A valid probe prints the session digest, frame/region/sensor counts and REPLAY_LAB analysis provenance.

## Reproduce the synthetic fixture and reference output

```sh
.venv/bin/python -m scripts.create_fixture --out ../runs/synthetic-fixture
.venv/bin/python -m aslishot_lab.cli probe-session ../runs/synthetic-fixture
.venv/bin/python -m aslishot_lab.cli replay --session ../runs/synthetic-fixture --config ../config/thresholds.v4.dev.json --out ../runs/synthetic-reference
```

The fixture is deliberately REPLAY_LAB. Check `../fixtures/synthetic-light-expected.json` and the hosted native parity test. For physical data and calibration, see `../reports/PHYSICAL_QA_PROTOCOL.md`. Verify actual signed archives with `.venv/bin/python -m aslishot_lab.cli verify --zip /private/evidence.zip --trusted-key /private/external-public-key.pem`. Integrity is separate from attestation and freshness.
