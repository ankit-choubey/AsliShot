import pytest

from aslishot_lab.v5.reuse import HistoricalImage, ReuseCandidate, candidates


def test_scoped_ranked_candidates_deduplicate_ids():
    history = [
        HistoricalImage("other", "private", "a"*64, 0),
        HistoricalImage("our", "near", "b"*64, 1),
        HistoricalImage("our", "exact", "a"*64, -1),
        HistoricalImage("our", "exact", "c"*64, 0),
        HistoricalImage("our", "far", "c"*64, 3),
    ]
    assert candidates("our", "a"*64, 0, history, 1) == [
        ReuseCandidate("exact", True, 64), ReuseCandidate("near", False, 1),
    ]
    assert len(candidates("our", "a"*64, 0, history, 1, limit=1)) == 1
    with pytest.raises(ValueError):
        candidates("our", "a"*64, 0, history, 65)
