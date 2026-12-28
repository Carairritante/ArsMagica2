# Orathion · Etapa 19 · Chegada em grupo

O conjurador é puxado sozinho. Na arena, ele permanece no centro e os convidados que aceitaram o chamado entram no mesmo plano da queda. A cena usa os personagens e skins dos jogadores. O servidor envia os identificadores de quem está na arena e o papel visual de cada um. Ao aceitar depois do início, o convidado entra no tempo atual da cena. O filme não recomeça.

Um convidado que já venceu o ritual cruza os braços. O primeiro sem vitória mergulha de peito para a frente. Os próximos abrem os braços para equilibrar o corpo, recolhem uma perna ou levam as mãos para trás. Essa escolha vale apenas para a chegada. As magias e os papéis da defesa do planeta continuam sendo avaliados na hora da defesa.

| Trecho | Movimento |
| --- | --- |
| Chamado e voz, 216–291 | Impulso, subida e desvio lateral |
| 292–353 | Tranco, recuperação e mão direita erguida para chamar ajuda |
| 354–400 | O quadril é puxado, o peito gira e os braços ficam para trás |
| Chegada, 0–76 | Abertura em leque na saída da fenda e plano frontal do grupo |
| 77–103 | Cada personagem freia e traz as pernas para baixo |
| 104–122 | Contato no disco, flexão e pausa de três ticks antes de levantar |
| 123 em diante | A câmera volta ao conjurador. Durante o plano aberto da arena, os convidados voltam às posições físicas |

## Ensaio de operador

- Use `/orathion treino chegada:veterano,mana,terra,raio` para ver cinco personagens com quatro dublês locais. Os dublês não lutam.
- Use `/orathion treino chegada` para comparar a versão solo.
- Use `/orathion treino chamado` para conferir a puxada inteira e testar os convites com outros jogadores.

A cena padrão de chegada usa `"groupArrival": true`. O instalador preserva as cenas editadas manualmente. Para conferir uma instalação antiga, compare os três roteiros em `config/amcinematics/scenes` com os do JAR antes de gravar.

## Verificação

O teste GroupArrivalTest amostra o roteiro e o esqueleto, valida as palmas, os pés, a volta à posição real e o enquadramento de um a cinco personagens em 4:3, 16:9 e 21:9. Em jogo, conferir as skins com dois clientes, entrada tardia, desconexão, cancelamento durante a queda e retorno dos equipamentos e da câmera. Conferir também o enquadramento com os efeitos da arena e os mods de renderização do pacote.

Implementação, testes e documentação por OpenAI Codex.
