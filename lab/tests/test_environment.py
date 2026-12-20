import sys

import cv2
import numpy as np
from PIL import Image
from cryptography.hazmat.primitives.asymmetric import ec
from jsonschema import Draft202012Validator


def test_supported_runtime():
    assert sys.version_info[:2] == (3, 12)
    image = np.zeros((8, 8), dtype=np.uint8)
    assert cv2.Laplacian(image, cv2.CV_64F).shape == image.shape
    assert Image.fromarray(image).size == (8, 8)
    assert Draft202012Validator({"type": "integer"}).is_valid(4)
    assert ec.generate_private_key(ec.SECP256R1()).curve.name == "secp256r1"
