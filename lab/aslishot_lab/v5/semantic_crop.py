"""V5 semantic targets may contain background or an absent component."""
from enum import Enum

from PIL import Image


class TargetKind(str, Enum):
    SURFACE = "SURFACE"
    BOUNDARY = "BOUNDARY"
    EXPECTED_COMPONENT = "EXPECTED_COMPONENT"
    CONTEXT = "CONTEXT"


def original_box(box, analysis_size, original_size, clockwise_to_upright):
    """Map clipped half-open upright edges to the original stored pixels."""
    aw, ah = analysis_size
    ow, oh = original_size
    if any(type(value) is not int for value in (*box, aw, ah, ow, oh, clockwise_to_upright)):
        raise ValueError("Pixel geometry must contain integers")
    if min(aw, ah, ow, oh) <= 0 or clockwise_to_upright not in (0, 90, 180, 270):
        raise ValueError("Invalid dimensions or rotation")
    width, height = (oh, ow) if clockwise_to_upright in (90, 270) else (ow, oh)
    if width * ah != height * aw:
        raise ValueError("Expected a full-frame, aspect-preserving analysis image")
    l, t, r, b = (min(max(edge, 0), extent) for edge, extent in zip(box, (aw, ah, aw, ah)))
    if l >= r or t >= b:
        raise ValueError("Empty target")
    l, t = l * width // aw, t * height // ah
    r, b = (r * width + aw - 1) // aw, (b * height + ah - 1) // ah
    return {
        0: (l, t, r, b),
        90: (t, oh-r, b, oh-l),
        180: (ow-r, oh-b, ow-l, oh-t),
        270: (ow-b, l, ow-t, r),
    }[clockwise_to_upright]


def upright_crop(image, box, analysis_size, clockwise_to_upright):
    """Prepare the selected original-resolution pixels for advisory inspection."""
    crop = image.crop(original_box(box, analysis_size, image.size, clockwise_to_upright))
    rotate = {
        90: Image.Transpose.ROTATE_270,
        180: Image.Transpose.ROTATE_180,
        270: Image.Transpose.ROTATE_90,
    }.get(clockwise_to_upright)
    return crop if rotate is None else crop.transpose(rotate)
