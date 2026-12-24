# Forge Cidade Aberta — pacote do jogo

Pacote pronto que o jogo baixa na tela de abertura (Splash).
Contém a cidade, o boneco e os carros em qualidade realista.

Regra do Felipe: toda funcionalidade ou ajuste novo sai como pacote novo
neste repositório, com `packVersion` maior no manifesto, e a Splash baixa
automaticamente na abertura — sem o jogador precisar caçar APK novo quando
for só pacote.

- `pack-manifest.json`: versão, tamanho e hash do pacote atual.
- `pack/v2/part-*.txt`: partes do pacote atual (juntadas pelo jogo após o download).
- `pack/v1/part-*.txt`: pacote anterior (test.6), mantido como histórico.
