# Rig do AMCinematics

Partir de src/main/java/am2/cinematics e src/main/resources/assets/amcinematics/scenes. Conferir a revisão. As extensões da etapa 3 exigem LegPose.java e os novos campos em Scene.parsePose. Na base 68990467 e nos builds anteriores do Modo Diretor, usar apenas os campos antigos.

| Etapa | Convenção |
|---|---|
| scene/Scene.java | 20 ticks/s nominais. Posições locais em blocos, X direita, Y cima, Z frente. Aplicar Scene.rotate pela orientação. stand é a marca do jogador. |
| scene/Pose.java | Graus. right e left usam [X,Y,Z,cotovelo]. X negativo ergue à frente, cotovelo negativo dobra. rightLeg e leftLeg usam [X,abertura,joelho]. Coxa negativa avança, joelho positivo dobra para trás. |
| client/Stance.java e LimbBender.java | Abertura tem sinal aplicado por lado. Pivô da pelve em 12 px, meia perna de 6 px. Pose.drop usa o maior alcance das pernas. Não garante pé travado. |
| client/BodyPerformer.java | ModelBiped, GL11. Inclinação da cabeça desconta a cintura. O modelo usa Y para baixo e frente −Z. Pose.toLocal inclui escala 0,9375. Usar Pose.hand para palmas. |
| client/ClientDirector.java | elapsed e partialTicks, time e animation divergem em pausas. strain combina perigo e esforço. Friends usa tempo próprio. |
| bosses/orathion/OrathionRig.java sob am2 | Conferir o rig compartilhado com o servidor. Frente local +Z. Uma unidade do gigante corresponde a dez blocos. Não aplicar a escala do jogador. |

move desloca o desenho inteiro. lean, roll e turn giram todo o corpo. waist flexiona no eixo X. Na etapa 3, usar a hierarquia abaixo. Conferir em /amdiretor impulso 14 se a cena de ensaio estiver disponível.

| Campo | Unidade e limite | Como dirigir |
|---|---|---|
| rootDrop | 0 a 10 pixels de modelo | Descida extra somada a Pose.drop das pernas. Usar com pés fixados para não enterrar as solas. |
| hipYaw | −90 a 90 graus | Girar pelve e descendentes em Y. |
| chestYaw | −90 a 90 graus | Torcer o tronco em relação à pelve. |
| chestRoll | −60 a 60 graus | Inclinar a linha dos ombros em Z. |
| headYaw | −85 a 85 graus | Virar o olhar em relação ao tronco. Conferir a orientação no render. |
| rightFoot e leftFoot | [direita, cima, frente] em blocos | Marcar o centro da sola em relação à posição original do jogador. Omitir para herdar. Usar null para soltar gradualmente. |

Para manter as duas solas em contato com uma superfície plana, começar com w=1, rootDrop=2, rightFoot=[0.23,0,-0.12] e leftFoot=[-0.20,0,0.18]. Usar os ângulos das pernas como base para a compensação automática de altura. A IK das pernas resolve a flexão no fim. O alvo pode ficar fora de alcance. Não há detecção de terreno ou IK de mãos. Não modificar o servidor nem a hitbox para corrigir o desenho.

Cada chave de pose herda a anterior, exceto tempo, easing, controles Bézier, delay e inertia. Declarar w=1 na primeira pose totalmente dirigida. head entre −80 e 80, waist entre −90 e 120, tremor entre 0 e 10. O parser aceita ângulos dos membros entre −180 e 180. Rejeitar hiperextensão visual mesmo dentro da faixa.
