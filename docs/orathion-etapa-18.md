# Orathion · A mão de apoio

Ao terminar uma dupla da terceira fase, Orathion se apoia no disco. A mão desce uma vez, sem dano de queda. O núcleo já está exposto durante a descida. Para bater na mão, espere o arco dourado aparecer sobre ela. A barra abaixo da vida e o relógio indicam o tempo restante da abertura inteira.

| Abertura | Núcleo exposto | Descida | Tempo para acertar a mão |
|---|---:|---:|---:|
| Dupla com um jogador em pé | 44 ticks | 8 ticks | 36 ticks |
| Dupla com mais de um em pé | 32 ticks | 8 ticks | 24 ticks |
| Exaustão longa ao responder a uma Dourada | 120 ticks | 16 ticks | 104 ticks |

Os segundos na tela usam 20 ticks por segundo. A duração acompanha o servidor. A contagem pode avançar em saltos sob latência. O aviso também funciona se o jogador começar a acompanhar o chefe no meio da abertura.

O servidor escolhe uma única posição tentando deixar a borda da mão a dois blocos de alguém em pé. Prefere um ponto alcançável por mais participantes e penaliza posições que cubram jogadores. Mantém os quatro cantos dentro do disco. Uma equipe espalhada pode precisar usar o núcleo à distância. Se a mão não aparecer, o aviso indica apenas o núcleo.

A mão e o núcleo compartilham o limite de 100 de dano por golpe e o intervalo de 10 ticks por jogador. As Leis continuam ativas. Sob Espelho use dano físico. Sob Silêncio evite o elemento indicado. A convocação final espera a abertura em curso terminar.

## Roteiro de verificação

1. Em uma cópia de teste, use `/orathion treino luta`. Na terceira fase deixe uma dupla terminar. Aproxime-se da mão e compare um ataque durante a descida com outro após o contato.
2. Repita na borda. Em dupla, teste primeiro com os jogadores próximos e depois em lados opostos. Confirme a mesma posição nos dois clientes e tente atingir mão e núcleo seguidamente.
3. Responda a uma Dourada, observe a abertura de seis segundos e compare a troca de fase com o fim normal. Confira o aviso sob Espelho, os dois idiomas e o desaparecimento das marcas ao sair.

Os testes isolados de geometria, sincronização e renderização usam simulações. A legibilidade, a colisão real e o comportamento em rede precisam de validação no Minecraft.

Implementação, testes e documentação desta etapa por OpenAI Codex.
