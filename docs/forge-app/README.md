# Feed de novidades do app oficial Sketchware Forge

O app oficial (Forge App) busca este feed em
https://felypesousa.github.io/Sketchware-Pro27/forge-app/news.json
(com reserva em raw.githubusercontent.com) ao abrir e a cada 6 horas em
segundo plano. Item novo gera notificação no aparelho de quem deixou os
avisos ligados. Sem internet, o app usa a última cópia salva; na primeira
abertura sem rede, usa as novidades embutidas.

## Como publicar uma novidade

1. Edite `news.json` nesta pasta.
2. Adicione o item novo no TOPO da lista `news`, com um `id` novo e único
   (nunca reutilize um id: é ele que marca o que já foi avisado).
3. Se for versão nova, atualize `latest.build`/`latest.version` e ponha a
   entrada nova no topo de `changelog`.
4. Atualize `updatedAt` e faça commit na branch `main`.

Em poucos minutos o GitHub Pages publica e os apps pegam na próxima
checagem (abertura do app ou até 6 horas em segundo plano).

Regra Play-safe: nunca colocar link de download de APK neste feed. Versão
nova se pega na comunidade oficial no Telegram.
