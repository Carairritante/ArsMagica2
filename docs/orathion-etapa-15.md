# Orathion · Inteligência de combate

Use `/orathion treino luta` em uma cópia de teste. Deixe a luta avançar naturalmente. O comando `/orathion ataque` continua forçando golpes para gravação e ignora a seleção automática.

## Como o chefe escolhe o ataque

Na primeira fase, teste primeiro no solo, depois no ar. Quando a maioria dos jogadores em pé está a mais de 13 blocos do piso, Orathion prefere o olhar. Se o grupo se concentra numa área cuja diagonal horizontal mede até 11 blocos, ele prefere os punhos. A altura tem prioridade. Ele usa cada golpe disponível uma vez por ciclo e evita repetir o último ao renovar a lista. A posição do grupo influencia a escolha inicial. A mira e o acompanhamento de cada magia conservam suas regras.

Na segunda fase, confira Tornado, Corte ao Mundo, Arsenal, Mão do Colosso e Passagem Arcana, nessa ordem. Entre as cinco primeiras Douradas entram os quatro golpes comuns, cada um uma vez, se a fase durar o suficiente. Depois, cada ciclo mistura os nove ataques.

Na terceira fase, o aviso do segundo golpe pode começar antes de terminar o primeiro. A sequência só ocorre se o segundo golpe ainda estiver disponível, sem Guardiões ativos nem aliados caídos no momento da escolha. A sequência termina depois de dois ataques. Compare os tempos em ticks desde o início do primeiro ataque quando o segundo entra na primeira oportunidade.

| Sequência | Último perigo do primeiro | Início do segundo | Primeiro impacto do segundo |
|---|---:|---:|---:|
| Punhos → Passagem Arcana | 135 | 117 | 177 |
| Varredura → Chuva de planetas | até 142 | 121 | 161 |
| Chuva de planetas → Mão do Colosso | 148 | 117 | 201 no solo ou 199 em grupo, sem atraso |
| Olhar → Punhos | 150 | 127 | 159 |

O Corte, o Arsenal e o Ponto Final ficam fora das duplas. Uma nova onda de Guardiões aguarda o fim do ataque em curso. Uma Lei já em vigor pode continuar. Na janela de exaustão, o chefe não inicia outro ataque.

## Verificação em grupo

1. Com dois jogadores em pé, compare os alvos das marcações diretas sucessivas. A escolha alterna. As áreas de dano ainda podem atingir ambos. Tornados e olhar continuam perseguindo por proximidade.
2. Deixe um jogador cair antes da próxima oportunidade de combinação. Confira que o segundo ataque não é acrescentado. Reviva o jogador e confira o retorno das duplas quando houver oportunidade.
3. Na fase três, leve a vida de acima de 15% até o piso de 5% durante um golpe. O chefe deve terminar a ação em curso, encerrar a Lei restante e chamar os dez Guardiões uma única vez. A vitória exige o limite de vida e o fim dos Guardiões.
4. Compare solo, dupla e grupo com latência. Observe a leitura dos avisos e o tempo real de fuga. Registre o par de ataques, a fase e o momento de qualquer sobreposição de dano.

As fórmulas de vida e dano, os tempos internos dos golpes, os pacotes de rede e os recursos da etapa 14 permanecem inalterados.
