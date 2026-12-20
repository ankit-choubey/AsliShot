"""Prepare center and overlapping regional inputs for advisory imdet research."""
from dataclasses import dataclass

import numpy as np
from PIL import Image


@dataclass(frozen=True)
class Region:
    name: str
    box: tuple[int, int, int, int]


def region_plan(width: int, height: int, *, minimum_side: int = 32) -> tuple[Region, ...]:
    if min(width, height, minimum_side) <= 0:
        raise ValueError("Invalid image or region dimensions")
    side = min(width, height)
    if side < minimum_side:
        return ()
    left, top = (width - side) // 2, (height - side) // 2
    regions = [Region("center", (left, top, left + side, top + side))]
    tile = side // 2
    if tile < minimum_side:
        return tuple(regions)
    for name, x, y in (("top-left", 0, 0), ("top-right", width-tile, 0),
                       ("bottom-left", 0, height-tile), ("bottom-right", width-tile, height-tile)):
        regions.append(Region(name, (x, y, x+tile, y+tile)))
    return tuple(regions)


def imdet_input(image: Image.Image, region: Region) -> np.ndarray:
    """RGB, CHW, float32 in [0,1]. Pillow kernels are a reference diagnostic."""
    crop = image.convert("RGB").crop(region.box)
    while min(crop.size) >= 512:
        crop = crop.resize((crop.width // 2, crop.height // 2), Image.Resampling.BILINEAR)
    pixels = np.asarray(crop.resize((256, 256), Image.Resampling.BILINEAR), dtype=np.float32)
    return np.ascontiguousarray(pixels.transpose(2, 0, 1) / 255)


def fake_score(logits: np.ndarray) -> float:
    logits = np.asarray(logits, dtype=np.float64)
    if logits.shape != (2,) or not np.isfinite(logits).all():
        raise ValueError("Expected two finite logits")
    shift = logits - logits.max()
    weights = np.exp(shift)
    return float(weights[0] / weights.sum())
