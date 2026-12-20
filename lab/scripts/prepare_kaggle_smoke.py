"""Prepare a private CPU kernel for asset verification or synthetic runtime smoke.

Run from lab: python -m scripts.prepare_kaggle_smoke --owner <account> --out ../runs/model-smoke [--inference]
Then explicitly push the reviewed private metadata with the Kaggle CLI.
"""
import argparse
import json
from pathlib import Path

from aslishot_lab.schema import ROOT, read_json

REMOTE = '''
if __name__ == "__main__":
    import platform, time, subprocess, sys
    started = time.monotonic()
    result = {"status":"FAILED", "runtime":platform.python_version(), "asset_id":ASSET["asset_id"], "revision":ASSET["revision"]}
    try:
        with tempfile.TemporaryDirectory() as temporary:
            path = provision(ASSET, Path(temporary))
            result["verification"] = verify_asset(path, ASSET)
            result["bundle"] = inspect_magictouch(path)
            result["status"] = "VERIFIED"
            if INFERENCE:
                # Only remote CPU; synthetic image, no private data or training.
                subprocess.run([sys.executable,"-m","pip","install","--disable-pip-version-check","--quiet","mediapipe==1.4.0"],check=True,timeout=140)
                import mediapipe as mp
                import numpy as np
                rgb=np.full((128,128,3),225,dtype=np.uint8)
                yy,xx=np.indices((128,128))
                object_mask=(xx>=30)&(xx<98)&(yy>=30)&(yy<98)
                rgb[object_mask]=[35,120,200]
                image=mp.Image(image_format=mp.ImageFormat.SRGB,data=rgb)
                vision=mp.tasks.vision
                options=vision.InteractiveSegmenterOptions(base_options=mp.tasks.BaseOptions(model_asset_path=str(path)))
                with vision.InteractiveSegmenter.create_from_options(options) as segmenter:
                    segmenter.set_image(image)
                    stroke=vision.InteractiveSegmenterStroke(brush_mode=vision.InteractiveSegmenterBrushMode.POSITIVE,points=[vision.InteractiveSegmenterStrokePoint(x=.5,y=.5)],is_completed=True)
                    first=np.array(segmenter.segment([stroke]).numpy_view(),dtype=np.float32,copy=True)
                    segmenter.set_image(image)
                    second=np.array(segmenter.segment([stroke]).numpy_view(),dtype=np.float32,copy=True)
                if first.size==0 or first.shape!=second.shape or not np.isfinite(first).all() or not np.isfinite(second).all(): raise ValueError("invalid mask")
                minimum=float(first.min()); maximum=float(first.max()); difference=float(np.max(np.abs(first-second)))
                if minimum<0 or maximum>1 or difference>1e-5: raise ValueError("unexpected mask values or repeat difference")
                result["inference"]={"mediapipe_version":mp.__version__,"input_shape":list(rgb.shape),"mask_shape":list(first.shape),"mask_min":minimum,"mask_max":maximum,"foreground_fraction":float((first>=.5).mean()),"repeat_max_abs_difference":difference,"mask_sha256":hashlib.sha256(first.tobytes()).hexdigest(),"fixture":"synthetic color rectangle; no IoU or accuracy claim"}
                result["status"]="INFERENCE_SMOKE_PASSED"
    except Exception as error:
        result["error_type"] = type(error).__name__
        # Error class and message from this synthetic public-asset run only.
        result["error_message"] = str(error)[:300]
        result["status"] = "FAILED"
    finally:
        result["elapsed_s"] = time.monotonic()-started
        Path("/kaggle/working/run.json").write_text(json.dumps(result,indent=2)+"\\n")
        print(json.dumps(result))
    if result["status"] not in ("VERIFIED","INFERENCE_SMOKE_PASSED"): raise SystemExit(1)
'''


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--owner",required=True)
    parser.add_argument("--out",type=Path,required=True)
    parser.add_argument("--inference",action="store_true")
    args=parser.parse_args()
    if not args.owner.replace("_", "").replace("-", "").isalnum(): raise ValueError("invalid Kaggle owner")
    asset=read_json(ROOT/"models/manifest.json")["assets"][0]
    args.out.mkdir(parents=True,exist_ok=True)
    module=(ROOT/"lab/aslishot_lab/model_assets.py").read_text()
    (args.out/"asset_smoke.py").write_text(module+"\nASSET = "+repr(asset)+"\nINFERENCE = "+repr(args.inference)+"\n"+REMOTE)
    metadata={"id":f"{args.owner}/aslishot-v4-magictouch-smoke","title":"AsliShot V4 MagicTouch smoke","code_file":"asset_smoke.py","language":"python","kernel_type":"script","is_private":True,"enable_gpu":False,"enable_internet":True,"dataset_sources":[],"competition_sources":[],"kernel_sources":[]}
    (args.out/"kernel-metadata.json").write_text(json.dumps(metadata,indent=2)+"\n")


if __name__=="__main__": main()
