import wave,re,os,shutil,difflib
import numpy as np
from piper import PiperVoice, SynthesisConfig
from faster_whisper import WhisperModel
v=PiperVoice.load('hu_HU-imre-medium.onnx'); m=WhisperModel('medium',compute_type='int8')
def load(p):
    w=wave.open(p); a=np.frombuffer(w.readframes(w.getnframes()),np.int16).astype(np.float32)/32768
    n=int(len(a)*16000/w.getframerate()); return np.interp(np.linspace(0,len(a)-1,n),np.arange(len(a)),a).astype(np.float32)
# szöveg | elvárt átirat | kötelező szavak
L='''Üdvözlöm Önöket, itt Gólváros!||gólváros
A mai játékosok: Niki, Máté, Réka, és persze Zsolt!||niki máté réka zsolt
Ma este Zsolt kezdi a játékot!||zsolt
A vevő Zsolt, új klubja: Mancseszter Junájtid!|A vevő Zsolt, új klubja Manchester United|zsolt manchester
Most Niki dob, és Máté fizet harminckét milliót!|Most Niki dob, és Máté fizet 32 milliót|niki máté
A kihívó most Niki, az ellenfél Zsolt!||niki zsolt
A két csapat: Réál Madrid, és a Juventusz! Elindult a labda!|A két csapat Real Madrid és a Juventus Elindult a labda|madrid juventus
Óriási védés!||védés
Ez kapufa! Még mindig remeg!||kapufa
Ez gól!||gól
Ez gól! Egyenlített a Juventusz!|Ez gól Egyenlített a Juventus|gól juventus
Ezt a nagymamám is bevágta volna!||nagymamám
Ez aranygól! Nyert Zsolt csapata!||aranygól zsolt
Uraim, ez a Nagydöntő!||nagydöntő
Az új bajnok: Réka! Neki gratulálunk!||réka
Az új bajnok: Zsolt! Neki gratulálunk!||zsolt'''.split('\n')
SET=[(1.0,.667,.8),(1.05,.5,.6),(1.1,.4,.5),(1.15,.4,.5),(1.15,.15,.2),(1.25,.4,.4),(1.0,.4,.4),(1.1,.667,.6)]
norm=lambda t:re.sub(r'(.)\1+',r'\1',re.sub(r'[^\w ]','',t.lower())).strip()
for d in('proba','hang'): shutil.rmtree(d,ignore_errors=True)
os.makedirs('hang'); out=[]
for k,l in enumerate(L):
    t,ref,must=l.split('|'); ref=ref or t; res=[]
    for i,(a,b,c) in enumerate(SET):
        p=f't_{k:02d}_{i}.wav'
        with wave.open(p,'wb') as f: v.synthesize_wav(t,f,syn_config=SynthesisConfig(length_scale=a,noise_scale=b,noise_w_scale=c))
        x=' '.join(s.text.strip() for s in m.transcribe(load(p),language='hu',beam_size=5)[0])
        ok=all(norm(w) in norm(x) for w in must.split())
        res.append((ok,difflib.SequenceMatcher(None,norm(ref),norm(x)).ratio(),p,x))
    res.sort(reverse=True)
    shutil.copy(res[0][2],f'hang/{k:02d}.wav')
    out.append(f'{k:02d} jó {sum(r[0] for r in res)}/8 | {res[0][0]} {res[0][1]:.2f} {res[0][3]}')
open('hang/atirat.txt','w',encoding='utf-8').write('\n'.join(out)+'\n')
