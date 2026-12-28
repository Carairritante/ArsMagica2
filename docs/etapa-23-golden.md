# Etapa 23 • Conjuração das Golden Spells

O personagem usa ombros, cotovelos, tronco e cabeça. O punho mantém a forma cúbica. O movimento das pernas, a câmera, os controles, a física e as regras de combate continuam sob o controle do jogo. A mudança se aplica à terceira pessoa e aos observadores. A mão em primeira pessoa mantém o desenho anterior.

| Magia | Momento para conferir em F5 e em outro cliente |
| --- | --- |
| Arsenal do Rei | Abertura assimétrica, espera com respiração depois dos 160 ticks e ordem com o braço direito no tick 7 da liberação. A primeira onda de dano continua no tick 18. Cancelar durante a carga deve abaixar os braços sem dar a ordem. |
| Mão do Colosso | Comparar um objeto leve com um golem. Conferir o apoio do braço esquerdo, a posição da aura e as saídas de soltar, arremessar e esmagar. Comparar com a Mão Arcana comum. |
| Corte do Mundo | Traçar duas diagonais opostas. A rotação cruza a linha no instante do impacto previsto pelo efeito. O corte comum mantém sua animação. |
| Tornado | Acompanhar o arco ascendente por 36 ticks. Os pacotes de detritos não devem reiniciar o gesto. |
| Passagem Arcana | Abrir a passagem e mantê-la ativa. A pose se encerra em 19 ticks. O nível da magia permanece igual. |

## Integração

A captura por Orathion e as cenas têm prioridade. O modelo temporário usa a pele e as camadas de armadura padrão e acompanha o item equipado. A restauração ocorre após desenhar o jogador, com limpeza adicional no fim do quadro e antes do próximo jogador. Conferir armadura encantada, livro e cajado, voo, caminhada, cancelamento, troca de dimensão e um jogador ao lado em repouso. Repetir com Futura3D e com efeitos desativados.

O servidor acrescenta um byte opcional ao fim de TK_HAND para o Colosso (0 para sustentar ou soltar, 1 para arremessar, 2 para esmagar) e dois inteiros opcionais a TORNADO_DEBRIS durante a abertura (conjurador e idade em ticks). Sem os campos adicionais, o cliente usa o comportamento anterior desses dois efeitos. Para observar todas as poses, usar o mesmo JAR nos dois lados.

GoldenPoseTest verifica trajetórias, cancelamentos, apoio, direção, expiração e isolamento de 15 identificadores. A simulação não valida o desenho OpenGL nem equivale a uma sessão multijogador.

Implementação, testes e documentação por OpenAI Codex sobre o trabalho dos autores do projeto.
