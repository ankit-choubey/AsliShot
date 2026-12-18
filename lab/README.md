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
