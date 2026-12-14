# Requires sherpa-onnx==1.13.8 and soundfile==0.14.0. Model: kokoro-multi-lang-v1_0.
from pathlib import Path
import sherpa_onnx
import soundfile as sf
import argparse
parser = argparse.ArgumentParser(description='Generate the bundled Spanish DJ presentations with Kokoro.')
parser.add_argument('--model-dir', type=Path, required=True)
root = parser.parse_args().model_dir.resolve()
config=sherpa_onnx.OfflineTtsConfig(model=sherpa_onnx.OfflineTtsModelConfig(kokoro=sherpa_onnx.OfflineTtsKokoroModelConfig(model=str(root/'model.onnx'),voices=str(root/'voices.bin'),tokens=str(root/'tokens.txt'),data_dir=str(root/'espeak-ng-data'),lang='es'),num_threads=2),max_num_sentences=1)
assert config.validate()
tts=sherpa_onnx.OfflineTts(config)
out=Path(__file__).resolve().parents[1]/'composeApp/src/commonMain/composeResources/files/dj'
out.mkdir(parents=True,exist_ok=True)
phrases={
'intro':'Hola. Soy tu DJ. Hoy vamos a mezclar la música que te gusta con canciones parecidas que quizá todavía no conoces. Ponte cómodo, que empezamos.',
'discovery':'Vamos a descubrir algo diferente. Estas canciones vienen de radios relacionadas con tus gustos. Si encuentras tu próxima favorita, guárdala para volver a escucharla.',
'familiar':'Volvemos a tu zona favorita. Un poco de la música que ya conoces, antes de seguir explorando nuevos sonidos. Disfruta este momento.'}
for name,sid in [('dora',28),('alex',29)]:
 for kind,phrase in phrases.items():
  audio=tts.generate(phrase,sid=sid,speed=0.96)
  assert len(audio.samples)>audio.sample_rate
  sf.write(out/f'{name}_{kind}.wav',audio.samples,audio.sample_rate,subtype='PCM_16')
  print(name,kind,len(audio.samples)/audio.sample_rate,flush=True)
(out/'KOKORO-LICENSE.txt').write_bytes((root/'LICENSE').read_bytes())
