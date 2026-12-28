import wave,re,os,shutil,itertools
import numpy as np
from piper import PiperVoice, SynthesisConfig
from faster_whisper import WhisperModel
v=PiperVoice.load('hu_HU-imre-medium.onnx'); m=WhisperModel('medium',compute_type='int8')
def load(p):
    w=wave.open(p); a=np.frombuffer(w.readframes(w.getnframes()),np.int16).astype(np.float32)/32768
    n=int(len(a)*16000/w.getframerate()); return np.interp(np.linspace(0,len(a)-1,n),np.arange(len(a)),a).astype(np.float32)
Z=['Zsolt','Zsólt','Zzsolt','[[ʒːolt]]','[[ʒˈolt]]','[[dʒˈolt]]','[[ʒˈoltː]]']
CZ=[('{} megvette!','zsolt'),('Gratulálok, {}!','zsolt'),('Jön {}, ő dob!','zsolt')]
G=['Gól!','Góól!','Góóóól!','[[ɡˈoːːːl]]!','[[ɡɡˈoːːl]]!','És gól!','És góóól!','Ez gól!','Bent van! Gól!','Micsoda gól!','Gól, gól, gól!']
S=['Sípszó!','Síp, szó!','[[ʃˈiːpsoː]]!','Itt a sípszó!','Megszólal a sípszó!','Sípol a bíró!','A bíró a sípjába fúj!','Kezdődik a meccs!','Elindult a labda!']
jobs=[(f'z{i}{j}',c.format(z),w) for i,z in enumerate(Z) for j,(c,w) in enumerate(CZ)]+[(f'g{i}',t,'gól') for i,t in enumerate(G)]+[(f's{i}',t,None) for i,t in enumerate(S)]
SET=[(1.0,.667,.8),(1.15,.4,.5),(1.15,.15,.2),(1.3,.4,.4)]
shutil.rmtree('proba',ignore_errors=True); os.makedirs('proba'); out=[]
norm=lambda t:re.sub(r'(.)\1+',r'\1',re.sub(r'[^\w ]','',t.lower())).strip()
for k,t,w in jobs:
    try: out.append(f'# {k} {t} FONEMA {v.phonemize(t)}')
    except Exception as e: out.append(f'# {k} {e}')
    for i,(a,b,c) in enumerate(SET):
        p=f'proba/{k}_{i}.wav'
        with wave.open(p,'wb') as f: v.synthesize_wav(t,f,syn_config=SynthesisConfig(length_scale=a,noise_scale=b,noise_w_scale=c))
        x=' '.join(s.text.strip() for s in m.transcribe(load(p),language='hu',beam_size=5)[0])
        ok=(w in norm(x)) if w else norm(t)==norm(x)
        out.append(f'{k}|{i}|{"OK" if ok else "--"}|{x}')
open('proba/atirat.txt','w',encoding='utf-8').write('\n'.join(out)+'\n')
