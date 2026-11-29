# Gravador de Tela para Zalith/Pojav (Fabric 1.21.1, ARM64)

Compilar: `sh gradlew build`. Instalar `build/libs/screenrecorder-1.1.0.jar` com o Fabric API.
Remova o mod teste-codec e a versão de PC.

- MP4 1920x1080, 60 FPS, H.264 20 Mbit/s e AAC 192 kbit/s, pelos codificadores do Android.
- **Sempre 60 FPS reais (quadro a quadro):** enquanto grava, cada quadro desenhado é gravado e faz o relógio do jogo
  (e o áudio) avançar exatamente 1/60 s. Se o aparelho for lento, o jogo roda em câmera lenta durante a gravação,
  mas o vídeo sai fluido, sem quadros repetidos ou descartados. Quanto mais lento o aparelho, mais demora para gravar.
- Mundo de um jogador: o servidor integrado segue o mesmo relógio. Em servidores remotos o mundo continua em tempo real
  (outros jogadores e mobs podem parecer mais rápidos que o vídeo).
- F9 ou os botões no menu ESC. Vídeos em `gravacoes/`, na pasta do jogo.
- `config/screenrecorder.properties`: renderDistance de 8 a 16.
- Telas 16:10 ficam com barras laterais. Botões de toque do lançador não são gravados.
- Som: remixado pelo mod (aproximação; não inclui efeitos de ambiente do jogo, microfone ou outros apps).
