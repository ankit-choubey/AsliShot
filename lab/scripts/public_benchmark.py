"""Private CPU diagnostic benchmark. Uses licensed public images; no live capture assertions."""
import hashlib, io, json, os, subprocess, sys, tempfile, time, urllib.request, zipfile
from pathlib import Path

REV='ac1fb7a5e8afc7f627bc859fdf0dc09954ee9b12'
COCO_REV='9e50abcdc1361852f34841af4939cbcd2d37c92f'
COCO=f'https://huggingface.co/datasets/merve/coco/resolve/{COCO_REV}'
MIDDLE='https://vision.middlebury.edu'
REPORT={'source_revision':REV,'coco_revision':COCO_REV,'level':'PUBLIC_DIAGNOSTIC_NOT_LIVE','checks':{},'downloads':[],'errors':{}}

def get(url,cap=32*1024*1024):
    with urllib.request.urlopen(urllib.request.Request(url,headers={'User-Agent':'AsliShot research benchmark'}),timeout=40) as response:
        raw=response.read(cap+1)
    if len(raw)>cap:raise ValueError('download cap')
    REPORT['downloads'].append({'url':url,'bytes':len(raw),'sha256':hashlib.sha256(raw).hexdigest()})
    return raw

def run():
    import tarfile
    if os.environ.get("ASLISHOT_PINNED")=="1":
        subprocess.run([sys.executable,"-m","pip","install","--quiet","--disable-pip-version-check","numpy==2.2.6","opencv-python-headless==4.12.0.88"],check=True,timeout=180)
    import numpy as np, cv2
    from PIL import Image
    work=Path(tempfile.mkdtemp()); archive=get(f'https://codeload.github.com/ankit-choubey/AsliShot/tar.gz/{REV}',10*1024*1024)
    with tarfile.open(fileobj=io.BytesIO(archive),mode='r:gz') as tar:
        for m in tar.getmembers():
            parts=Path(m.name).parts
            relative=Path(*parts[1:])
            if m.isfile() and (str(relative).startswith('lab/aslishot_lab/') or str(relative) in ('models/manifest.json','config/thresholds.v4.dev.json')):
                target=work/relative;target.parent.mkdir(parents=True,exist_ok=True);target.write_bytes(tar.extractfile(m).read())
    sys.path.insert(0,str(work/'lab'))
    from aslishot_lab.quality import quality_metrics
    from aslishot_lab.tracking import corners,track_pair,homography
    from aslishot_lab.geometry import geometry_summary
    from aslishot_lab.light import light_maps
    from aslishot_lab.model_assets import provision,verify_asset
    REPORT['environment']={'python':sys.version.split()[0],'numpy':np.__version__,'opencv':cv2.__version__}
    def decode(raw):return cv2.imdecode(np.frombuffer(raw,np.uint8),cv2.IMREAD_GRAYSCALE)
    def stage(name,fn):
        try:REPORT['checks'][name]=fn()
        except Exception as e:REPORT['errors'][name]={'type':type(e).__name__,'detail':str(e)[:250]}
    def flow():
        images=zipfile.ZipFile(io.BytesIO(get(MIDDLE+'/flow/data/comp/zip/other-gray-twoframes.zip')))
        gt=zipfile.ZipFile(io.BytesIO(get(MIDDLE+'/flow/data/comp/zip/other-gt-flow.zip')))
        results=[]
        for name in sorted(gt.namelist()):
            if not name.endswith('.flo'):continue
            scene=Path(name).parent.name
            candidates=sorted(n for n in images.namelist() if scene in Path(n).parts and n.endswith('.png'))
            if len(candidates)!=2:continue
            a,b=[decode(images.read(n)) for n in candidates];raw=gt.read(name)
            if raw[:4]!=b'PIEH':continue
            w,h=np.frombuffer(raw[4:12],'<i4'); actual=np.frombuffer(raw[12:],'<f4').reshape(h,w,2)
            if a.shape!=(h,w):continue
            p=corners(a,np.full_like(a,255));q,ok=track_pair(a,b,p);i=np.rint(p).astype(int);i[:,0]=np.clip(i[:,0],0,w-1);i[:,1]=np.clip(i[:,1],0,h-1);truth=actual[i[:,1],i[:,0]]
            eligible=np.isfinite(truth).all(1)&(np.abs(truth)<1e8).all(1); valid=eligible&ok
            err=np.linalg.norm((q-p)[valid]-truth[valid],axis=1)
            results.append({'scene':scene,'eligible':int(eligible.sum()),'retained':int(valid.sum()),'mean_epe_px':float(err.mean()) if len(err) else None,'within_2px':int((err<=2).sum())})
        if not results:raise ValueError('no matching ground truth pairs')
        return results
    def illumination():
        result=[]
        for scene in ('Cloth1','Cloth3','Bowling1','Plastic','Wood1'):
            base=f'{MIDDLE}/stereo/data/scenes2006/ThirdSize/{scene}'
            try:
                a,b=[decode(get(f'{base}/Illum{i}/Exp1/view1.png')) for i in (1,2)]
                exp=[get(f'{base}/Illum{i}/Exp1/exposure_ms.txt').decode().strip() for i in (1,2)]
                mask=np.zeros_like(a,bool);h,w=a.shape;mask[h//4:3*h//4,w//4:3*w//4]=True
                # Repeated recorded pair is a signal-processing proxy, not actual torch events or noise.
                metrics,reason=light_maps([a,b,a,b,a,b],[0,1,0,1,0,1],mask)
                result.append({'scene':scene,'exposure_ms':exp,'metrics':metrics['metrics'] if metrics else None,'reason':reason,'repeated_pair_proxy':True})
            except Exception as e:result.append({'scene':scene,'error':type(e).__name__,'detail':str(e)[:120]})
        return result
    stage('middlebury_flow',flow)
    if os.environ.get('ASLISHOT_FLOW_ONLY') == '1':return
    stage('middlebury_illumination',illumination)
    def coco_checks():
        data=json.loads(get(COCO+'/annotations/instances_val2017.json',64*1024*1024))
        cats={c['id']:c['name'] for c in data['categories']}; imgs={i['id']:i for i in data['images']}; people={a['image_id'] for a in data['annotations'] if cats[a['category_id']]=='person'}
        expanded=os.environ.get('ASLISHOT_EXPANDED')=='1'
        names=('backpack','suitcase','bottle','cup','laptop','book','bowl','vase','handbag','keyboard','mouse','remote','cell phone','clock','toaster','teddy bear') if expanded else ('backpack','suitcase','bottle','cup','laptop','book','bowl','vase')
        selected=[]; seen=set()
        for cat in names:
            options=[a for a in data['annotations'] if cats[a['category_id']]==cat and a['iscrowd']==0 and isinstance(a['segmentation'],list) and a['image_id'] not in people and imgs[a['image_id']]['license']==4 and (.035 if expanded else .08)<a['area']/(imgs[a['image_id']]['width']*imgs[a['image_id']]['height'])<.7]
            for a in sorted(options,key=lambda a:hashlib.sha256(str(a['id']).encode()).hexdigest()):
                if a['image_id'] in seen:continue
                selected.append(a);seen.add(a['image_id'])
                if sum(cats[x['category_id']]==cat for x in selected)>=3:break
                if expanded and len(selected)>=36:break
            if expanded and len(selected)>=36:break
        REPORT['coco_selection']={'requested':36 if expanded else 24,'selected':len(selected),'image_license':'COCO license 4 CC BY 2.0','exclude_person_annotations':True,'split':'val2017','selection':'fixed annotation ID hash, 3 per category; expanded area >= 3.5%' if expanded else 'fixed annotation ID hash, 3 per category'}
        model=None; segmenter=None
        try:
            subprocess.run([sys.executable,'-m','pip','install','--quiet','--disable-pip-version-check','mediapipe==1.4.0','pycocotools'],check=True,timeout=180)
            import mediapipe as mp
            from pycocotools import mask as maskutil
            asset=json.loads((work/'models/manifest.json').read_text())['assets'][0];model=provision(asset,work/'models');REPORT['model_verification']=verify_asset(model,asset)
            vision=mp.tasks.vision;segmenter=vision.InteractiveSegmenter.create_from_options(vision.InteractiveSegmenterOptions(base_options=mp.tasks.BaseOptions(model_asset_path=str(model))))
        except Exception as e:REPORT['errors']['segmentation_setup']={'type':type(e).__name__,'detail':str(e)[:250]}
        rows=[]
        for a in selected:
            info=imgs[a['image_id']]; row={'image_id':info['id'],'annotation_id':a['id'],'category':cats[a['category_id']],'license':info['license'],'source':info.get('flickr_url')}
            try:
                raw=get(COCO+'/val2017/'+info['file_name']);rgb=np.array(Image.open(io.BytesIO(raw)).convert('RGB'));h,w=rgb.shape[:2];
                if segmenter is not None:mask=maskutil.decode(maskutil.merge(maskutil.frPyObjects(a['segmentation'],h,w))).astype(bool)
                else:
                    mask=np.zeros((h,w),np.uint8)
                    for polygon in a['segmentation']:cv2.fillPoly(mask,[np.rint(np.array(polygon).reshape(-1,2)).astype(np.int32)],1)
                    mask=mask.astype(bool)
                scale=min(1.,640/max(h,w));size=(round(w*scale),round(h*scale));rgb=cv2.resize(rgb,size,interpolation=cv2.INTER_AREA);mask=cv2.resize(mask.astype(np.uint8),size,interpolation=cv2.INTER_NEAREST)>0;y=cv2.cvtColor(rgb,cv2.COLOR_RGB2GRAY);m=mask.astype(np.uint8)*255
                q=quality_metrics(y,m);blur=quality_metrics(cv2.GaussianBlur(y,(15,15),4),m);dark=quality_metrics(np.full_like(y,5),m);glare=quality_metrics(np.full_like(y,255),m)
                row['quality']={'original_laplacian':q.get('laplacian_variance'),'blur_laplacian':blur.get('laplacian_variance'),'dark_fraction':dark.get('dark_fraction'),'glare_fraction':glare.get('glare_fraction')}
                # Known warp of real image, explicitly synthetic transform.
                H=np.array([[1,.015,4],[-.01,1,6],[0,0,1]],float);warped=cv2.warpPerspective(y,H,size);p=corners(y,m);q,ok=track_pair(y,warped,p);true=cv2.perspectiveTransform(p.reshape(-1,1,2),H).reshape(-1,2);err=np.linalg.norm((q-true)[ok],axis=1);fit,inliers=homography(p[ok],q[ok]);row['known_warp']={'points':len(p),'retained':int(ok.sum()),'mean_epe_px':float(err.mean()) if len(err) else None,'estimated_homography':fit is not None,'inliers':int(inliers.sum()) if inliers is not None else 0}
                on=np.clip(y.astype(np.int16)+24,0,255).astype(np.uint8);result,reason=light_maps([y,on,y,on,y,on],[0,1,0,1,0,1],mask);row['known_light']={'metrics':result['metrics'] if result else None,'reason':reason,'synthetic_delta_codes':24}
                if segmenter is not None:
                    dist=cv2.distanceTransform(mask.astype(np.uint8),cv2.DIST_L2,5);yy,xx=np.unravel_index(dist.argmax(),dist.shape);segmenter.set_image(mp.Image(image_format=mp.ImageFormat.SRGB,data=rgb));stroke=vision.InteractiveSegmenterStroke(brush_mode=vision.InteractiveSegmenterBrushMode.POSITIVE,points=[vision.InteractiveSegmenterStrokePoint(x=(xx+.5)/size[0],y=(yy+.5)/size[1])],is_completed=True);pred=np.array(segmenter.segment([stroke]).numpy_view(),copy=True).squeeze()>=.5
                    if pred.shape!=mask.shape:raise ValueError('mask shape mismatch')
                    count,labels=cv2.connectedComponents(pred.astype(np.uint8),connectivity=4);label=labels[yy,xx];component=labels==label if label else np.zeros_like(pred);intersection=int((component&mask).sum());union=int((component|mask).sum());row['segmentation']={'iou':intersection/max(union,1),'tap_foreground':bool(label),'pred_pixels':int(component.sum()),'gt_pixels':int(mask.sum())}
                row['status']='OK'
            except Exception as e:row.update(status='ERROR',error=type(e).__name__,detail=str(e)[:180])
            rows.append(row)
        if segmenter is not None:segmenter.close()
        return rows
    stage('coco_public',coco_checks)

if __name__=='__main__':
    started=time.monotonic()
    try:run()
    except Exception as e:REPORT['errors']['runner']={'type':type(e).__name__,'detail':str(e)[:250]}
    REPORT['elapsed_s']=time.monotonic()-started
    Path('/kaggle/working/public-benchmark.json').write_text(json.dumps(REPORT,indent=2,allow_nan=False)+'\n')
    print('checks',list(REPORT['checks']),'errors',REPORT['errors'])
