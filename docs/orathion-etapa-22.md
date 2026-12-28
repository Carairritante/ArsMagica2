# Etapa 22 · Os quatro braços de Orathion

O ombro direito conduz o soco, o braço esquerdo faz a guarda e o par de trás sustenta a carga em dois tempos. O peito acompanha o golpe e a cabeça compensa parte da inclinação. A força do gesto cresce ao longo das três fases.

| Movimento | Tempo em ticks | O que observar |
|---|---|---|
| Soco | −12 a −1, 0 a 3, 4 a 13 | O ombro recua, o punho firma no impacto e o corpo volta ao eixo. Na fase três, o movimento se repete nos contatos 32, 58 e 84. |
| Passagem | Mesmo intervalo em torno de cada contato | A palma sobe de baixo do disco. O peito faz o movimento inverso ao do soco. |
| Varredura | 10 antes, 34 de passagem, 10 de recuperação | O tronco segue a posição lateral da mão e troca de lado na volta. |
| Mão do Colosso | 0 a 7 e durante a captura | O corpo avança e os dedos se fecham. A tensão cede com a abertura da mão em seis ticks. |
| Planeta | Durante a tração e a disputa | O par da frente recolhe as mãos enquanto o par de trás abaixa e sustenta o esforço. A respiração continua durante a pausa do roteiro. |

## Sincronização

O cliente usa a leitura de entidades já feita para as poses de captura. Cada Orathion recebe as mãos da própria arena e consulta a idade interpolada delas no momento do desenho. A mão projetada e o corpo usam o mesmo relógio, mesmo quando o observador entra durante uma sequência. A mira do ataque de olhar e a pose de exaustão têm prioridade.

Na luta, os ombros giram em torno do núcleo e a cabeça em torno do rosto. Os cotovelos se movem com os pulsos fixos nos alvos originais. Na cinemática, os pulsos podem sair desses pontos e os feixes acompanham as palmas. Permanecem os tempos de dano, avisos, áreas de acerto, regras de resgate, pacotes e limite de 15 jogadores.

## Conferência em jogo

1. Em uma instância de teste, use uma conta de operador em sobrevivência e execute `/orathion treino luta`. Faça os ensaios separadamente.
2. Use `/orathion ataque 0` na terceira fase e observe os três socos de perfil. Compare com a palma ascendente de `/orathion ataque 14`.
3. Com `/orathion ataque 1`, confira os dois sentidos da varredura. Com `/orathion ataque 13`, compare uma esquiva, uma captura até o fim e um resgate antecipado. Repita com um observador.
4. Use `/orathion treino planeta` e mantenha Usar item pressionado. Confira os quatro feixes nas palmas durante a disputa e na retomada do movimento.

Os testes locais utilizam o esqueleto do projeto e simulações Java isoladas. A conferência visual no Minecraft e no modpack continua pendente.

Implementação, testes e documentação por OpenAI Codex.
