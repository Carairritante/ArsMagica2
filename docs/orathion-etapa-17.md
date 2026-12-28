# Orathion · Esquiva e contra-ataque

Na luta automática, Orathion considera as pedras, o granizo, os raios marcados, os meteoros e as poças de fogo dos Guardiões antes de anunciar o Arsenal ou a Mão do Colosso. Ataques em curso terminam normalmente. O servidor segura novas conjurações dos Guardiões e a chuva passiva de fogo durante a preparação da rota, até o fim do Arsenal ou o fechamento da Mão.

## O que observar

| Golpe | Solo | Grupo |
|---|---|---|
| Arsenal | O abrigo aparece no primeiro tick. A primeira rajada vem no 178. | Todos em pé devem ter um caminho até o mesmo círculo. |
| Mão do Colosso | Após 50 ticks de perseguição, a marca fica fixa por 34 ticks. | A marca fica fixa por 32 ticks. |
| Golpe comum após ataque direto de um Guardião | Pelo menos 24 ticks entre os inícios | Pelo menos 14 ticks |
| Fim de dupla na terceira fase | 44 ticks para atacar o núcleo | 32 ticks para atacar o núcleo |

A exaustão maior de uma Dourada rebatida substitui a abertura curta. Uma Lei já ativa pode continuar. O número de participantes em pé determina os tempos.

O servidor simula trajetos retos a 0,26 bloco por tick. Reserva 10 ticks de reação no Arsenal solo, 7 em grupo e 5 para a Mão. Amplia os perigos registrados em 0,55 bloco e dois ticks de cada lado. O cálculo não prevê empurrões, lentidão, latência ou decisões posteriores do jogador.

Sem rota, o chefe aguarda antes do anúncio e descarta a escolha após 200 ticks. A Mão confere outra vez a saída no fim da perseguição. Se o caminho fechou, ela pode seguir o jogador por mais 60 ticks e desistir. Depois que a marca fixa aparece, ela não muda de lugar.

## Teste no Minecraft

1. Use `/orathion treino luta` em uma instância de teste. Compare o Arsenal com pedras caindo e com poças ativas. Observe as oito rajadas entre os ticks 178 e 248 e a espada no 312.
2. Repita com dois jogadores em bordas opostas. Corram para o mesmo abrigo. Na Mão, desvie na diagonal junto à borda e confira o resgate em caso de captura.
3. Na terceira fase, observe uma dupla completa e ataque o núcleo na recuperação. Compare com a exaustão longa ao responder a uma Dourada.
4. Para isolar os avisos use `/orathion ataque 12` e `/orathion ataque 13`. Os comandos forçados pulam a seleção automática. Use a luta natural para avaliar as rotas.

Os testes isolados cobrem áreas ativas em horários diferentes, bordas opostas, 360 direções de fuga e bloqueio por fogo. A validação visual e de rede exige uma partida no Minecraft.

Implementação e testes desta etapa por OpenAI Codex.

Na [etapa 18](orathion-etapa-18.md), a abertura para contra-ataque ganha uma mão ao alcance do jogador, marca de contato e contagem regressiva.
