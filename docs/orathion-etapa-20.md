# Orathion com até 15 jogadores

O conjurador ocupa a primeira vaga. O chamado aceita até 14 convidados. O servidor confere a capacidade ao aceitar o convite e ao entrar na arena. O limite vale por arena.

## Chegada e escudo

Na chegada, o grupo completo ocupa três fileiras. O veterano cruza os braços e os demais alternam quatro poses, entre elas o mergulho. A câmera sobe na freada. Cada participante tem seu próprio lugar no disco.

Com até quatro convidados, cada aliado mantém sua cena individual. Com mais convidados, até quatro lançam magia ao mesmo tempo. Se todos ajudarem desde o começo, são até quatro planos coletivos e um plano final do veterano. A 20 ticks por segundo, a sequência de ajuda leva no máximo 23,5 segundos nesse caso, contando a pausa final. O conjurador ainda precisa sustentar o escudo. O bônus de velocidade tem o limite equivalente ao de três ajudantes e um veterano.

## Combate

| Jogadores de pé | Planetas por impacto simultâneo | Acertos por olho, um ou vários olhos | Acertos para resgatar |
| --- | --- | --- | --- |
| 1 a 5 | 1 | 6 ou 3 | 5 |
| 6 a 10 | até 2 | 7 ou 4 | 6 |
| 11 a 15 | até 3 | 8 ou 5 | 7 |

A chuva mantém a quantidade de planetas de cada fase e os 40 ticks de aviso. Os centros de impactos simultâneos ficam a pelo menos 18 blocos de distância. Se faltar espaço, os planetas restantes caem depois. Os alvos de Orathion se alternam nos grupos grandes. Quando há mais jogadores do que Guardiões, os ecos livres reavaliam quem recebeu menos ataques, sem interromper golpes em curso.

A vida nominal chega a 108.000 com 15 jogadores. Se o atributo de vida tiver um teto menor, a luta converte o dano e a cura por Silêncio para manter as proporções. Sair da arena não diminui a vida máxima. Espadas continuam sem causar dano direto a Orathion. A contribuição física contra os ecos continua limitada.

## Como conferir

Em um mundo de teste, com permissão de operador, use um comando por vez.

- `/orathion treino chegada:15` mostra a chegada com o conjurador e 14 dublês.
- `/orathion treino ajuda:15` começa na cena do planeta com o mesmo elenco.
- `/orathion treino chegada` permite comparar a chegada solo.

Os dublês só participam das cenas. Para validar o combate em rede, inicie o ritual real e aceite 14 convites. Confira o bloqueio de uma vaga adicional, a câmera de um convidado, as transições de fase e o retorno de todos. Compare a chuva com o grupo reunido e espalhado, e repita com 10 e 5 jogadores de pé.

Os testes automatizados e as simulações isoladas cobrem a matemática do combate e das poses. A experiência com 15 clientes reais no modpack ainda precisa de validação em jogo.

Implementação, testes e documentação por OpenAI Codex.
