# Rig verificado na base 68990467

Partir de src/main/java/am2/cinematics e src/main/resources/assets/amcinematics/scenes. Conferir novamente quando o código mudar.

| Etapa | Convenção |
|---|---|
| scene/Scene.java | 20 ticks/s nominais. Posições locais em blocos, X direita, Y cima, Z frente. Aplicar Scene.rotate pela orientação. stand é a marca do jogador. |
| scene/Pose.java | Graus. right e left usam [X,Y,Z,cotovelo]. X negativo ergue à frente, cotovelo negativo dobra. rightLeg e leftLeg usam [X,abertura,joelho]. Coxa negativa avança, joelho positivo dobra para trás. |
| client/Stance.java e LimbBender.java | Abertura tem sinal aplicado por lado. Pivô da pelve em 12 px, meia perna de 6 px. Pose.drop usa o maior alcance das pernas. Não garante pé travado. |
| client/BodyPerformer.java | ModelBiped, GL11. Inclinação da cabeça desconta a cintura. O modelo usa Y para baixo e frente −Z. Pose.toLocal inclui escala 0,9375. Usar Pose.hand para palmas. |
| client/ClientDirector.java | elapsed e partialTicks, time e animation divergem em pausas. strain combina perigo e esforço. Friends usa tempo próprio. |
| bosses/orathion/OrathionRig.java sob am2 | Conferir o rig compartilhado com o servidor. Frente local +Z. Uma unidade do gigante corresponde a dez blocos. Não aplicar a escala do jogador. |

Não existe root independente no JSON base. Usar pernas e waist para compressão. move desloca o desenho inteiro. lean, roll e turn giram todo o corpo. waist só flexiona no eixo X. Para torcer o peito independentemente, planejar extensão do renderer e da matemática de anexos em conjunto.

Cada chave de pose herda a anterior, exceto tempo e easing. Declarar w=1 na primeira pose totalmente dirigida. head entre −80 e 80, waist entre −90 e 120, tremor entre 0 e 10. O parser aceita ângulos dos membros entre −180 e 180. Rejeitar hiperextensão visual mesmo dentro da faixa.
