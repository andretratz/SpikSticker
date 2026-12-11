# SpikSticker

App Android que transforma áudios de memes (ou do seu celular) em figurinhas de WhatsApp com som.

## Como funciona

O WhatsApp só aceita som em figurinhas criadas no próprio editor dele; pacotes de outros apps
continuam só com imagem WebP. Então o app prepara tudo e o último passo é no WhatsApp:

1. Busque um meme no catálogo ou escolha um áudio do celular (ou compartilhe um áudio para o app).
2. Corte o trecho (até ~5 s é o recomendado) e escolha uma imagem.
3. **Gerar figurinha** salva na galeria, pasta `SpikSticker`:
   - `*_figurinha.mp4`: vídeo 512×512 com som (H.264 + AAC);
   - `*_trecho.m4a`: só o áudio cortado;
   - `*_figurinha.webp`: figurinha estática (≤100 KB) para quem ainda não tem figurinhas com som.
4. No WhatsApp: figurinhas › Criar › escolha o vídeo › botão de som › Som original › enviar.

## Estrutura

| Pasta | O que tem |
|---|---|
| `app/src/main` | Código comum: telas (Compose), geração com Media3 Transformer, cliente do catálogo |
| `app/src/semAnuncios` | Versão sem anúncios: todas as fontes (inclui Freesound) |
| `app/src/comAnuncios` | Versão com anúncios: AdMob (IDs de **teste**) e só fontes liberadas para uso comercial |
| `core` | Regras puras em Kotlin, com testes: política de fontes, corte, tamanhos de figurinha |
| `backend` | Catálogo (FastAPI + SQLite): busca, denúncia, coletores do Myinstants, Openverse e Freesound |
| `prototipo-web` | Primeiro protótipo em página web |

## Compilar o app

Requer JDK 17+ e Android SDK 36 (ou abra a pasta no Android Studio).

```
./gradlew :core:test
./gradlew assembleSemAnunciosDebug      # ou assembleComAnunciosDebug
```

O app já traz uma cópia do catálogo em `app/src/main/assets/catalog.json` (memes do Myinstants,
BR e EUA) e busca nela sem internet. Os áudios em si são baixados da origem na hora de usar.
Para usar um servidor do catálogo, preencha `CATALOG_URL` em `app/build.gradle.kts`
(no emulador, `http://10.0.2.2:8000`); se ele não responder, o app volta para a cópia embutida.

Atualizar a cópia embutida:

```
cd backend
.venv/bin/python -m spik_catalog.crawl myinstants --region br --pages 6
.venv/bin/python -m spik_catalog.crawl myinstants --region us --pages 6
.venv/bin/python -m spik_catalog.export ../app/src/main/assets/catalog.json
```

## Rodar o catálogo

```
cd backend
python -m venv .venv && .venv/bin/pip install -r requirements.txt
.venv/bin/python -m spik_catalog.crawl myinstants --region br --pages 2
.venv/bin/python -m spik_catalog.crawl myinstants --region us --pages 2
.venv/bin/uvicorn spik_catalog.api:app --port 8000
.venv/bin/python -m pytest tests
```

## Regras das fontes

- O catálogo guarda **só metadados e o link de origem**. O áudio é baixado pelo celular, na hora de usar.
- Os coletores respeitam o robots.txt, esperam 3 s entre páginas e se identificam no User-Agent.
- Som denunciado some da busca na hora, até ser revisado.
- Versão com anúncios = uso comercial: sem Freesound (API grátis só para uso não comercial) e,
  no Openverse, só licenças que permitem uso comercial. A regra está em
  `core/.../SourcePolicy.kt` e em `backend/spik_catalog/db.py` (mantenha as duas iguais).

## Pendências

- Testar num celular com WhatsApp de verdade (MP4 aceito no editor, duração máxima do som).
- Openverse: o robots.txt do `api.openverse.org` bloqueia acesso automático, então o coletor recusa.
  Ver se os termos da API permitem uso por programa antes de liberar.
- Freesound precisa de chave (`FREESOUND_TOKEN`).
- 101 Soundboards, Voicy, Blerp e Tuna: ainda sem coletor.
- Trocar os IDs de teste do AdMob pelos reais antes de publicar.
