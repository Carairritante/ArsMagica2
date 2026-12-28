# Mão do Colosso • mão 3D, golpes e chefes

A Mão do Colosso deixa de usar a aura da Mão Arcana e ganha um braço gigante próprio. A malha é feita em código na primeira vez que a magia aparece, sem textura nova e sem shader. Itens soltos e projéteis apanhados continuam com a aura antiga.

## Controles

| Comando enquanto segura | O que faz | Mana |
| --- | --- | --- |
| Ataque | Toma impulso por 6 ticks e arremessa | Só a de segurar |
| Agachar + ataque | Ergue por 7 ticks, bate no chão em 3 e continua segurando | 300 |
| Botão do meio | Esmaga; com Desmembrar, despedaça | 200, ou a do desmembrar |
| Roda do mouse | Aproxima e afasta | Nenhuma |
| Girar a câmera rápido | O corpo preso acerta quem estiver no caminho | Nenhuma |

A dica com os três primeiros comandos aparece por 4,5 s nas primeiras cinco vezes de cada sessão.

## Números

| Regra | Valor |
| --- | --- |
| Alcance | 28 blocos, mais 8 por Alcance, até 60 |
| Arremesso | 3,1 blocos por tick, até 3,9 com Velocidade; um corpo de 200 blocos³ perde cerca de um terço |
| Dano do arremesso | Até 36, mais 14% da vida máxima do alvo |
| Dano no chão | 26, mais 12% da vida máxima |
| Dano ao esmagar | 18, mais 10% da vida máxima |
| Chefes | 2% a 3% da vida máxima no lugar da porcentagem acima, e as defesas do próprio chefe continuam valendo |
| Teto por golpe | 400; em jogadores vale o teto da Mão Arcana |
| Marca no chão | Até 120 blocos, só os que o jogador pode quebrar |
| Chefe preso | 160 ticks, menos 20 por golpe; depois, 200 ticks sem poder ser pego |

Os números ficam em `ColossusRules`. `Colossus_Grabs_Bosses` desliga os chefes e `Colossus_Terrain` desliga a marca no chão.

## Rede

TK_HAND leva, só para o Colosso, a fase do golpe, a idade dela, o ponto do chão e o desgaste. O cliente aceita o pacote antigo, mas servidor e cliente devem usar o mesmo JAR para ver os golpes. TK_ACTION ganhou a ação 4, bater no chão. TK_FX ganhou os efeitos 5, 6 e 7.

## Para conferir no jogo

- Golem, grupo de zumbis com Raio de ação, rocha arrancada do chão e um Guardião.
- Primeira e terceira pessoa, e um segundo jogador olhando.
- Servidor dedicado, Futura3D, Angelica e uma placa de vídeo real.

`ColossusRulesTest` e `ColossusRigTest` verificam regras, trajetórias, marca no chão, malha e dedos. Eles não validam o desenho OpenGL.

Implementação, testes e documentação por Claude (Anthropic) sobre o trabalho dos autores do projeto.
