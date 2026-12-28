# Orathion · Reações à captura

## Abertura

O primeiro fechamento da mão no tick 247 provoca uma torção e o jogador escapa. No 291, o peito recua, os joelhos dobram e o jogador procura apoio. A mão direita se ergue para lançar o orbe. A puxada começa no 354 e o corpo desaparece no 400.

As duas aberturas, `chamado` e `voz`, compartilham a sequência. O campo de visão abre mais quatro graus nas chaves 330 e 353 para manter os pés acima da faixa inferior. A duração, os cortes, as asas e os eventos de áudio continuam nos tempos anteriores.

## Mão do Colosso

O servidor identifica o alvo no instante do acerto. Quem já venceu o ritual firma o tronco e alterna o braço de apoio. Quem ainda não venceu recua e se debate com os joelhos alternados. A vitória considerada é a registrada no personagem, sem relação com o equipamento ou a ordem no grupo.

A mão sincroniza o identificador do jogador e o histórico de vitória nos campos 21 e 22 do DataWatcher. O campo 20 continua indicando se a captura está ativa e o progresso do resgate. O cliente usa a idade da mão desde o contato para escolher a pose, inclusive ao começar a observar com o golpe em curso. O desenho da pelve mantém uma altura fixa em relação à posição do jogador.

Enquanto a pose está ativa, os eventos do modelo ocultam temporariamente a armadura e o item desenhado na terceira pessoa. A câmera continua livre. O inventário, a mira, o dano, as condições de fuga e os 5 a 7 acertos para resgatar continuam iguais. A pose termina com o resgate, a fuga, a interrupção ou o fim dos 70 ticks. Cliente e servidor devem usar a mesma versão.

## Conferência em jogo

1. Use `/orathion treino chamado` junto ao altar de esmeralda. Compare com `/orathion treino voz` e observe a mão de lançamento entre os ticks 316 e 332.
2. Em uma instância de teste com permissão de operador, entre em sobrevivência, use `/orathion treino luta` e depois `/orathion ataque 13`. Fique no alvo até o fechamento da mão. Confira a reação em terceira pessoa e pelo cliente de um observador.
3. Repita com um personagem que já venceu o ritual e outro sem vitória. O treino não concede a vitória. Compare um resgate antecipado com uma captura completa. Confira se os demais membros do grupo mantêm o próprio equipamento visível.
4. Verifique a troca de câmera, a saída da dimensão e o retorno ao modelo habitual no modpack, incluindo o Futura3D quando instalado.

Os testes de pose usam o esqueleto do projeto. As simulações isoladas do ataque cobrem grupos de 1, 5, 6, 10, 11 e 15 jogadores. A validação visual com clientes reais continua pendente.

Implementação, testes e documentação por OpenAI Codex.
