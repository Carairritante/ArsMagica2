# Ferramentas Externas de Cinemáticas (`tools/cinematics/`)

Conjunto de utilitários fora do Minecraft para pré-visualização rápida, mixagem de áudio offline e importação das cenas declarativas (`src/main/resources/assets/amcinematics/scenes/*.json`) no Blender.

## 1. Pré-visualizador 3D local em Three.js (`preview/`)

Permite revisar enquadramento, cortes, curvas `Scene.Ease`, *letterbox* (`16:9` / `4:3` / `21:9`), legendas, *frustum* de câmera, malha real do Orathion (`orathion.bin.gz`) e formações multiplayer (`groupArrival`, `0–14` aliados) direto no navegador, sem abrir o Minecraft 1.7.10 a cada ajuste no JSON.

```bash
python3 tools/cinematics/preview/serve.py --port 8765
# Abra http://127.0.0.1:8765/tools/cinematics/preview/
```

Atalhos no navegador:
- `Espaço`: tocar / pausar (`20 TPS` reais ou `0.25x`–`2.0x`)
- `←` / `→` (`Shift` para ±5 ticks): avançar ou recuar tick a tick
- `C`: alternar entre **Câmera da Cena** e **Diretor (Órbita + Frustum)**
- `R`: recarregar o JSON do disco imediatamente após salvar uma edição

## 2. Mixagem automática de áudio para gravações do `/amdiretor` (`mux_audio.py`)

O `/amdiretor gravar <cena>` exporta vídeo mudo em passo determinístico (`<cena>_raw.mp4`), uma *contact sheet* (`contact_sheet.png`), os arquivos `.ogg` extraídos em `audio/` e o manifesto com os timestamps exatos de `SOUND` e `score` (`audio_manifest.json`), gerando o vídeo final `<cena>.mp4` automaticamente ao terminar.

Se quiser remixar manualmente a partir da pasta da captura, passe o diretório da captura (com `--raw`, `--out` e `--ffmpeg` opcionais):

```bash
python3 tools/cinematics/mux_audio.py <pasta_da_captura> \
  --raw <pasta_da_captura>/<cena>_raw.mp4 \
  --out <pasta_da_captura>/<cena>.mp4 \
  --ffmpeg ffmpeg
```

## 3. Importador Blender `bpy` para trailers (`blender_import.py`)

Importa o mesmo JSON da cena (câmera com FOV vertical, `roll`, cortes e as 11 curvas `Scene.Ease`), a malha do Orathion (`orathion.bin.gz` com 11 slots de material), os empties de atores/grupo e os marcadores na timeline (`CUT`, `TITLE`, `IMPACT`, `SHAKE`, `FADE`, `SFX`, `MUSIC`).

O mapeamento de coordenadas segue a convenção padrão de mapas Minecraft 1.7.10 exportados via **Mineways** ou **jMc2Obj + MCprep** (`(mx, my, mz) -> (mx, -mz, my)`):

```bash
blender --background --python tools/cinematics/blender_import.py -- \
  src/main/resources/assets/amcinematics/scenes/orathion_chegada.json \
  --fps 60 --res-x 1920 --res-y 1080 \
  --anchor 0 64 0 --yaw 0 --group 4 \
  --save orathion_chegada.blend
```

Para validar o script, os cálculos de curva e a decodificação de `orathion.bin.gz` fora do Blender:

```bash
python3 tools/cinematics/blender_import.py \
  src/main/resources/assets/amcinematics/scenes/orathion_chegada.json --dry-run
```
