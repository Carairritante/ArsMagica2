# Orathion · A mão de apoio

Ao terminar uma dupla da terceira fase, Orathion se apoia no disco. A mão desce uma vez, sem dano de queda. Perto da câmera, a mão de apoio fica translúcida para preservar a visão. O núcleo já está exposto durante a descida. Para lançar uma magia na mão, espere o arco dourado aparecer sobre ela. A barra abaixo da vida e o relógio indicam o tempo restante da abertura inteira.

| Abertura | Núcleo exposto | Descida | Tempo para acertar a mão |
|---|---:|---:|---:|
| Dupla com um jogador em pé | 44 ticks | 8 ticks | 36 ticks |
| Dupla com mais de um em pé | 32 ticks | 8 ticks | 24 ticks |
| Exaustão longa ao responder a uma Dourada | 120 ticks | 16 ticks | 104 ticks |

Os segundos na tela usam 20 ticks por segundo. A duração acompanha o servidor. A contagem pode avançar em saltos sob latência. O aviso também funciona se o jogador começar a acompanhar o chefe no meio da abertura.

O servidor escolhe uma única posição tentando deixar a borda da mão a dois blocos de alguém em pé. Prefere um ponto alcançável por mais participantes e penaliza posições que cubram jogadores. Mantém os quatro cantos dentro do disco. Uma equipe espalhada pode precisar usar o núcleo à distância. Se a mão não aparecer, o aviso indica apenas o núcleo.

A mão e o núcleo compartilham o limite de 100 de dano por golpe e o intervalo de 10 ticks por jogador. As Leis continuam ativas. Sob Espelho, quebre a runa com magia antes de voltar a atacar Orathion. Sob Silêncio evite o elemento indicado. A convocação final espera a abertura em curso terminar.

## Espadas e magia

Apenas feitiços reconhecidos pelo AM2 podem atingir os alvos de Orathion. O componente de dano físico de um feitiço continua válido. Um golpe comum de espada não tira vida do chefe, não resgata um aliado e não conta no Tornado, na runa ou no Ponto Final. Um ataque recusado não consome o intervalo da próxima magia.

As espadas que usam a classe ItemSword ajudam contra os Guardiões invocados. Cada acerto válido desconta até 2,5% da vida inicial. O grupo compartilha um intervalo de 20 ticks e um limite total de 10% por Guardião. A ajuda deixa pelo menos um ponto de vida. O limite continua valendo após cura. O efeito da arma não é executado, inclusive o da Espada do Infinito.

O Arsenal dos Reis exclui Orathion, as partes dele e os Guardiões deste encontro para impedir execuções por armas guardadas. Os Guardiões dos rituais normais mantêm as regras anteriores.

## Roteiro de verificação

1. Em uma cópia de teste, use `/orathion treino luta`. Na terceira fase deixe uma dupla terminar. Aproxime-se da mão e compare um feitiço durante a descida com outro após o contato.
2. Repita na borda. Em dupla, teste primeiro com os jogadores próximos e depois em lados opostos. Confirme a mesma posição nos dois clientes e tente atingir mão e núcleo seguidamente.
3. Responda a uma Dourada, observe a abertura de seis segundos e compare a troca de fase com o fim normal. Confira o aviso sob Espelho, os dois idiomas e o desaparecimento das marcas ao sair.

4. Em uma cópia do modpack, tente usar a Espada do Infinito diretamente e pelo Arsenal. Compare uma espada comum e uma encantada. Confira que um feitiço funciona logo depois e que dois jogadores compartilham o limite contra o mesmo Guardião.
5. Fora do encontro, repita com um Guardião comum e uma criatura para conferir a ausência de mudanças.

Os testes isolados de geometria, sincronização e renderização usam simulações. A legibilidade, a colisão real e o comportamento em rede precisam de validação no Minecraft.

Implementação, testes e documentação desta etapa por OpenAI Codex.
