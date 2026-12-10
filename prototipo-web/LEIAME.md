# AudioStick: protótipo v0.1

Página web que pega um áudio (arquivo local ou link) e uma imagem, corta o trecho e gera três arquivos para fazer uma figurinha com som no WhatsApp.

## Como usar

**Só com arquivos locais:** abra `index.html` no Chrome ou Edge (dois cliques). Não precisa instalar nada.

**Com extração por link (YouTube, Instagram, TikTok etc.):**

```
pip install yt-dlp
# ffmpeg precisa estar no PATH (Windows: winget install ffmpeg)
python server.py
```

Depois abra http://localhost:8000. O servidor roda só no seu computador.

## O que a página gera

| Arquivo | Para quê |
|---|---|
| `*_figurinha.mp4` | Vídeo 512×512 com a imagem e o som. É o principal: WhatsApp › Criar figurinha › escolher o vídeo › botão de som › Som original. |
| `*_trecho.wav` | O áudio cortado, para a opção "Arquivo de áudio" do editor, ou para enviar como áudio. |
| `*_figurinha.webp` | Figurinha estática 512×512, para quem ainda não tem figurinhas com som. |

## Por que não sai uma figurinha com som pronta

O WhatsApp lançou figurinhas com som (Android e iPhone, liberando aos poucos desde o fim de novembro de 2026), mas o som só é adicionado no editor do próprio app. Pacotes de figurinhas de outros apps continuam aceitando só WebP, sem áudio. Por isso o protótipo prepara o vídeo e o áudio, e o último passo é feito no WhatsApp.

## Suposições (a confirmar)

- **Limite de ~5 s de áudio.** Vem de um teste em versão beta, não de especificação oficial. A página avisa acima disso, mas não bloqueia.
- **MP4 aceito pelo editor.** O Chrome/Edge no Windows grava MP4 com áudio AAC. Navegadores que não gravam AAC saem com áudio Opus, e o Firefox grava WebM, que o celular pode recusar.
- **WAV aceito em "Arquivo de áudio".** Não há lista oficial de formatos; se não aceitar, o próximo passo é exportar M4A/MP3.
- **Fundo transparente** vale para a figurinha WebP. No vídeo vira branco, porque MP4 não tem transparência.
- **Links:** sem o `server.py`, só links diretos de arquivos de sites que liberam acesso (CORS) funcionam. Use só conteúdo que você tem direito de usar.

## Testado

Chrome no Linux (automatizado): link direto, upload de MP3 e PNG, corte de 2 s a 5 s, geração de WebP 512×512, WAV de 3,0 s e MP4 H.264 512×512. O `server.py` extraiu MP3 de um link via yt-dlp. **Ainda não testado num WhatsApp de verdade.**
