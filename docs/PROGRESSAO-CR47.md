# Progressão até o nível 99 (CR-47)

O código fica em `am2.progression`. `ProgressRules` tem só números e é testado sozinho.

## De onde vem a experiência

- **Magias** (`MageXp`): cada componente que funciona dá `0,05 × raiz(mana / 300)`, com o mana antes do desconto da afinidade. Cada componente tem uma reserva que enche com o tempo, então clicar mais rápido não rende mais.
- **Magias fortes**: tudo que o mago lança soma em um limite por segundo, perto do que rende um componente de 1.300 de mana sem parar. Até ele, o XP é inteiro; o que passa vale um décimo. Do 50 ao 90, lutando sem parar, três elementos com 1.851 de mana levam cerca de 10 horas (seriam 4), e uma área de 23 mil, cerca de 7. Magias simples não mudam.
- **Em luta** (até 10 segundos depois de bater ou apanhar): 1,5 vez.
- **Rotina**: fora de luta, repetir o mesmo componente rende cada vez menos, até um quarto, e volta ao normal em 10 minutos.
- **Primeiras vezes** (`Deed`), uma vez por jogador:

| Façanha | XP |
|---|---|
| Água, Terra | 30 |
| Arcano, Vida, Ar, Raio | 80 |
| Fogo, Inverno, Natureza, Ender | 150 |
| Fusão do Mundo | 200 |
| Magia Dourada | 100 |
| Afinidade completa | 60 |
| Magia Prata | 15 |

No máximo três níveis de uma vez. O que sobra vira inspiração: as próximas magias ensinam o dobro até ela acabar.

- **Combinação nova** (`NewMix`): a primeira vez que dois ou mais efeitos da mesma parte da magia funcionam juntos dá 10% do XP do nível atual, até cinco por dia (relógio do servidor). Ordem, forma e modificadores não fazem uma combinação nova. Cada efeito precisa ter funcionado ao menos uma vez. O que passar do limite não é gasto: vale em outro dia. Zona, Onda e outras magias que ficam no lugar não contam, como já não davam XP. No criativo e no nível 99 também não.

## Pontos, patentes e mana

- Pontos azuis até o 20, verdes até o 40, vermelhos até o 50, como antes. Depois do 50, um vermelho a cada quatro níveis (54 a 98).
- Patentes (`MageRank`): Aprendiz (Compêndio), Mago (um Guardião), Mestre Arcano (Fusão), Arquimago (uma Dourada), Ascendente (Orathion).
- A barra de mana enche em 90 segundos no nível 0 e em 60 no 99.

## Vitória dividida

`FightRoll` guarda quem deu três golpes, ou ajudou quem luta, nos últimos cinco minutos. Quem só olha não ganha. Quem morreu ou saiu recebe ao voltar, enquanto o servidor não reiniciar.

## Configuração

`config/AM2/AM2.cfg`, seção `progression`. Vale a do servidor.

| Chave | Padrão | O que faz |
|---|---|---|
| `XP_Multiplier` | 1.0 | Multiplica o XP das magias |
| `XP_Fight_Bonus` | 1.5 | Quanto vale lutar |
| `XP_Routine` | true | Repetir parado rende menos |
| `Shared_Guardian_Victory` | true | Vitória para todos que lutaram |
| `First_Time_Rewards` | true | XP das primeiras vezes |
| `First_Time_Rewards_Multiplier` | 1.0 | Multiplica esse XP |
| `First_Time_Rewards_Retroactive` | **false** | Paga também o que já estava feito antes desta versão |
| `New_Mix_Percent` | 10 | Quanto do nível vale uma combinação nova (0 desliga) |
| `New_Mix_Per_Day` | 5 | Quantas combinações novas valem por dia |
| `Red_Point_Every_Levels` | 4 | Pontos vermelhos depois do 50 (0 desliga) |
| `Ranks` | true | Patentes |
| `Golden_In_Stages` | true | Douradas desde o 60 com metade da força, 75 com três quartos, 90 inteiras; Tornado até F2, F4 e F5 |
| `World_Fusion_Grows` | **false** | Fusão dá 40.000 de mana na hora e o resto até o 99; quem já fez fica com tudo |

Com `World_Fusion_Grows` em `false`, a Fusão dá 80.000 de mana de uma vez. Com `Golden_In_Stages` em `false`, as Douradas voltam a pedir nível 90. Enquanto a Dourada cresce, a exaustão do Arsenal dos Reis cresce junto (350, 525 e 700), porque o limite no nível 60 é 601.

## Onde fica guardado

`PlayerPersisted.am2progress` no jogador: façanhas, inspiração, pontos vermelhos já dados, passos da Jornada, objetivo e patente. O cliente recebe uma cópia pelo pacote 111.
