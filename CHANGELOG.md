# Alterações de manutenção do AM2.5 LE

## CR-47 — 25/12/2026 (as cenas e o chamado do Orathion, o Primeiro Mago)

- **Chamado**: agachado, clique na esmeralda do círculo de World Fusion com o Compêndio Arcano na mão e, soltas junto dela, uma essência de cada um dos dez elementos e uma Essência Pura. Só quem chama precisa de nível 99, World Fusion, dez Guardiões e Mana Shield; o chat diz o que falta. O círculo fica montado.
- **Chegada**: o livro se apaga, o espaço rasga e uma mão gigante leva o jogador, que tenta escapar com um escudo e, antes de sumir, manda um chamado de mana. Quem tem nível mágico 1 ou mais vê o chamado por 30 segundos e aceita (Y) ou recusa (N), também pelo chat; cabem quatro.
- **Planeta**: ele gasta toda a mana para puxar um mundo. Quem chamou segura o botão de usar para sustentar um Mana Shield do tamanho da arena: sozinho são 8 segundos e 75% da mana, e cada amigo que segura o botão ajuda pela metade. Soltar por 4 segundos perde.
- **Morte** e uma cena curta de derrota, com as frases dele em ouro no céu.
- **A luta ainda não existe**: as cenas passam uma depois da outra e tudo o que o ritual pegou volta para o jogador.
- `/orathion treino [chamado|chegada|planeta|morte|derrota]` (operador) mostra as cenas sem requisitos. `ir`, `sair` e `refazer` continuam, agora no mesmo comando.
- Configuração nova em `amcinematics.cfg`: `orathion.ativado` e `orathion.nivelMinimo`.
- No motor de cenas: atores maiores que a distância de visão (desenhados junto com o céu), corpo que é levado, virado ou escondido, e a pausa `sustain`.

## CR-47 — 25/12/2026 (sons do Orathion, o Primeiro Mago)

- 41 sons novos (`arsmagica2:orathion.*`), feitos de gravações como os dos Guardiões: a chegada, o convite, o planeta, a morte, o corpo dele e a dimensão. Ele não tem boca, então nada é voz: ouro que range, um fôlego que só entra e um sino com a quinta por cima, que toca sempre que é dele que se trata. A frase da vitória não tem nada disso, porque não é dele.
- As cenas são em estéreo. O que vem do corpo ou da ilha tem um canal só, para se ouvir de que lado vem; um teste confere.
- `OrathionSounds` (cliente) toca o que está a mais de cem blocos, mantém os sons contínuos (`loop`) enquanto alguém os chama e dá o ambiente da dimensão.
- Os sons só tocam quando o corpo, as cenas e a dimensão dele entrarem no mod. O JAR cresce uns 2 MB. Medidos por números, não ouvidos.
- Receita em `tools/guardians/orathion_sounds.py`; o segundo em que cai cada golpe está nos comentários.

## CR-47 — 25/12/2026 (o corpo do Orathion, o Primeiro Mago)

- Primeira peça do Boss final: a entidade `Orathion` (id 241), com 180 blocos do pé ao alto do elmo. O corpo é liso, fora do estilo de blocos: quatro braços com dedos que dobram, manto aberto para um universo, elmo de seis chifres, cabelo ao vento, um aro de ouro com runas e onze planetas em volta.
- Nove poses que se misturam (parado, agarrar, lançar, apontar, punho, puxar o planeta, no limite, exausto e morrendo), elmo que vira pó, cabeça que segue o jogador mais próximo, e morte com rachaduras de luz.
- O corpo é uma malha guardada na placa de vídeo e dobrada lá mesmo (`OrathionRig`, `OrathionBody`, dois shaders). É a primeira vez que o mod usa shaders: sem suporte, aparece uma versão simples e parada.
- Ele aparece além da distância de visão e segura o próprio chunk enquanto houver jogador a até 512 blocos. `AMChunkLoader` descarta bilhetes de entidade de outra sessão em vez de quebrar ao ler as coordenadas que eles não têm.
- Ainda não luta, não leva dano e não nasce sozinho: ritual, cenas e arena vêm em outras mudanças. Os sons que ele chama chegam com o PR dos sons.
- Malha feita por `tools/orathion/build_body.py`. O JAR cresce uns 0,8 MB. Visto num cliente pequeno, com placa de vídeo simulada; o peso num computador de verdade e o Angelica não foram testados.

## CR-47 — 25/12/2026 (sons novos dos dez Guardiões, feitos de gravações)

- Todos os sons dos dez Guardiões foram refeitos com gravações de verdade: feras, trovões, explosões, pedra, gelo, água, vento, fogo, madeira, sinos e cordas, mais graves, ao contrário e em camadas. Os momentos de cada golpe continuam onde estavam. São mais altos e guardam mais do que um alto-falante de celular consegue tocar.
- Os sons que mais se repetem (dor, voz de espera, golpes curtos) têm duas ou três versões, e o jogo sorteia uma.
- **Voz dos Guardiões**: o som de espera, de dor e de morte só alcançava 16 blocos e quase sumia na borda da arena. Agora alcança 64 em todos os dez.
- As armaduras de Guardião e a do Arquimago usam alguns desses sons, então elas também mudam.
- As gravações são de domínio público (CC0), renderizadas pelo earshot. Fontes em `tools/guardians/recorded.md`, receitas em `tools/guardians/*_sounds.py`, o que elas dividem em `recorded.py`.
- O JAR cresce uns 2 MB. Medido por números e aberto num cliente pequeno; não ouvido em jogo.

## CR-47 — 25/12/2026 (JAR menor, etapas 2 e 3)

- O JAR caiu de 45,2 para uns 26,3 MB, já com os dez chefes novos.
- **Saiu o que ninguém mais usava**: dez sons antigos (os ataques de antes dos Guardiões do Raio, do Fogo e do Inverno, o ataque da vaca infernal e o aviso de magia liberada) e a imagem `lightning_sigil`, que o raio novo substituiu. O Playground não usa nenhum deles. Um teste confere que todo som tem arquivo e todo arquivo tem som.
- **Círculos de conjuração**: os 13 arquivos tinham os mesmos cubos. Agora há um só (`geometry.mesh`), e cada variante guarda onde fica cada face na sua imagem (`.uv`). O desenho é idêntico.
- **Efeito Psychedelic em código**: a névoa colorida é calculada quando a fase começa, e a teia é desenhada em 3D. As duas agora se movem. São parecidas com as imagens de antes, não iguais, e cobrem a tela inteira em qualquer escala de interface. Saíram 12 imagens.
- **Menos cores**: ícones de magia, prévias da bússola, partículas, telas, alguns blocos e as imagens de dentro dos modelos passaram para 256 cores quando a diferença é pequena. Os quatro fundos da árvore de habilidades viraram JPEG (`SkillTree_*.jpg`); um pacote de recursos que troque o `.png` antigo precisa do nome novo.
- **Sons mais comprimidos**: os dos chefes novos foram gerados de novo pelos mesmos scripts, direto na qualidade final. Os demais foram recomprimidos, com a mesma duração, a não ser por poucos milésimos de segundo no fim de alguns.
- Asas, escudo, corte, arsenal, Passagem Arcana e os corpos e efeitos dos chefes não perderam cor. Os sons das asas também não mudaram.
- `tools/shrink_assets.py` faz o mesmo com arquivos novos. Rodar de novo não muda o que já foi reduzido.
- Testado num cliente pequeno, com fotos da mesma cena antes e depois: ícones, árvore, prévias, os 11 raios contínuos, os círculos e o Psychedelic. Não testado: pack completo, Angelica, servidor dedicado e os sons ouvidos em jogo.

## CR-47 — 25/12/2026 (Armadura do Arquimago em estilo anime: a soma das quatro)

- **Visual**: quatro modelos novos. Porcelana branca, ouro e pano da noite estrelada: coroa de fênix com penas, peitoral com a pedra da Terra, ombreiras de três camadas, manoplas, capa de duas caudas que voa com a corrida, saia e grevas com asas de Ender. Quatro pedras flutuam em volta (fogo, terra, água e fim), e com o conjunto completo há um círculo mágico nas costas. São 187 caixas escritas por `tools/armor/archmage_armor.py` e uma textura de 3,5 KB. Ícones novos de `tools/armor/archmage_icons.py`.
- **Cada peça tem todos os poderes da peça de Guardião de que é feita**: o capuz os do elmo do Fogo, as vestes os da armadura da Terra, as calças os dos Orbes de Água e as botas os das Botas do Ender. Os três que cancelam a morte agem um de cada vez.
- **E mais**: capuz com visão noturna; vestes com 2 de absorção por segundo até 60 (era 1 até 38) e nada empurra; calças que baixam a mana das magias em 20% e a fadiga em 40%; botas com 50% mais velocidade e voo ao segurar pular. Como o voo usa o pulo, o Passo Sombrio delas sai só na tecla dele.
- **Atributos**: o conjunto segura 96% do dano (era 90%) e não se gasta. Cada peça sozinha segura mais que a de Guardião de que é feita: capuz 40%, vestes 82%, calças 45%, botas 35%, multiplicando entre si. Se quebrasse no golpe mortal, não poderia impedi-lo.
- **Conjunto completo**: magias 35% mais fortes (era 10%), duração 2,5 vezes (era 2), mana de volta em 35% do tempo (era 50%). Lançar ao céu continua.
- **Magia Suprema**: cada magia acende uma pedra; com as quatro acesas, as magias causam o dobro de dano por 6 segundos.
- **Domínio do Arquimago** (tecla H): o chão vira o céu da noite, 14 blocos em volta, por 10 segundos. A cada 0,6 segundo uma pedra golpeia os inimigos (12 mais 4% da vida, até 40; nos Guardiões, só 12). Dentro dele o mago recebe metade do dano e recupera mana. Descansa 1 minuto. As pedras acesas e o descanso aparecem sobre a barra de mana.
- **Defeito antigo**: qualquer criatura ferida ficava com resistência a empurrão de -1 ou 1 gravada, um golpe sim e outro não. Retirado; jogadores que já tinham o valor errado o recuperam ao entrar.
- Saíram os modelos antigos das Antenas, dos Orbes e do peitoral, que só o Arquimago ainda usava.
- Compêndio e dicas em português e inglês.
- Testado em jogo num cliente pequeno, em mundo de um jogador: cada peça sozinha, as quatro juntas, golpes de 100, socos, três golpes mortais seguidos, Magia Suprema, Domínio e o descanso dele, defeito do empurrão. Não testado: servidor dedicado, outro jogador, PvP, Angelica/shaders, som ouvido no jogo e o pack completo. Nome CR-47 mantido; identificar pelo SHA-256.

## CR-47 — 25/12/2026 (Orbes de Água: a perneira do Guardião da Água em estilo anime)

- **Visual**: calça de água funda, joelhos e fivela de ouro, cinto de duas cordas de água trançadas, um casaco de correntes que voa com a corrida e cinco Gotas girando em volta. Tudo é desenhado por código, sem imagem nova. O ícone, o item na mão e no chão usam o mesmo desenho.
- **Proteção**: segura 40% do dano que uma armadura segura (antes, nada), dá 5 corações a mais, gasta metade da durabilidade e não gasta com fogo. A conta dela multiplica a das outras peças em vez de somar, para ninguém chegar à imunidade.
- **Cinco Gotas**: cada golpe gasta uma e passa pela metade. Uma volta a cada 4 segundos, ou 1,75 na água e na chuva. Quando a última acaba, fica uma cópia falsa que atrai os monstros (uma a cada 15 segundos). As Gotas aparecem ao lado da barra de itens.
- **Passo da Maré**: pular correndo e agachar no ar. Uma onda leva o jogador uns 10 blocos, nada o acerta por 0,6 segundo, e quem está no caminho leva 16 e é arrastado. Gasta uma Gota.
- **Corpo d'Água**: o golpe que mataria não mata. O jogador fica com 40% da vida, as cinco Gotas de volta, 2,5 segundos sem levar dano e invisível, e duas cópias falsas. Descansa 2 minutos. O vazio e o comando de matar continuam matando.
- **Cópias falsas**: duram 8 segundos ou 3 golpes e estouram com 14 de dano e lentidão. Chefes não são enganados. Animais, aldeões, bichos domados, invocações, aliados e terrenos protegidos ficam de fora dos golpes.
- **Água**: andar sobre água parada (agachar mergulha), enxergar e minerar dentro dela, apagar o fogo do corpo, recuperar vida quando molhado e 30% menos mana em magias que têm água. Respirar e não ser empurrado continuam.
- Compêndio e dicas do item em português e inglês.
- Testado em jogo num cliente pequeno, em mundo de um jogador: Gotas, volta delas, golpe mortal, cópias, Passo da Maré com zumbis, andar, mergulhar e subir da água, desconto de mana, ícone e barra. Não testado: servidor dedicado, outro jogador, Angelica/shaders, som ouvido no jogo e o pack completo. Nome CR-47 mantido; identificar pelo SHA-256.

## CR-47 — 25/12/2026 (Elmo do Guardião do Fogo: visual de anime, fornalha, sopro e renascimento)

- **Visual**: as antigas Antenas viraram um elmo inteiro, com o rosto do Guardião como máscara de guerra: basalto, laca vermelha, crista de ouro, presas, chifres e uma juba de chamas que reage à corrida. Tudo desenhado por código com texturas do próprio jogo, sem imagem nova no JAR. O id do item (`fire_ears`) e a receita do capuz do Arquimago não mudaram.
- **Atributos**: absorve 35% de todo dano (antes, nada), mostra 5 de armadura e tem o dobro da durabilidade. A prioridade 3 em `ArmorProperties` faz a absorção multiplicar com a das outras peças, em vez de somar até a imunidade.
- **Fornalha** (0 a 100 de calor): dar golpes, levar golpes e beber fogo aquecem; descanso e água esfriam. Cheia, dá mais 40% de dano em tudo e 90% em fogo, e corta mais 20% do dano recebido.
- **Bebe fogo e lava**: a imunidade continua, e agora cada meio segundo de fogo devolve 1 de vida e 2% da mana.
- **Fogo azul**: ao chegar em 100 e até cair a 40, mais 25% de dano, e o fogo do elmo fere quem tem resistência a fogo, pela metade.
- **Resposta**: quem fere de perto recebe 4 de fogo (8 em azul, 12 como estrela) e queima.
- **Sopro do Inferno**: agachar duas vezes gasta 35 de calor e sopra por 2 segundos, até 11 blocos (14 em azul, 17 como estrela). Não fere aliados, animais domados nem invocações do jogador, e não funciona voando ou na água.
- **Renascer da Fênix**: a morte é cancelada a cada 4 minutos, com metade da vida, efeitos ruins retirados, explosão de 40 em 9 blocos e 12 segundos como estrela branca. O tempo fica no jogador, então trocar de elmo não ajuda. O vazio e `/kill` ainda matam.
- Uma chama ao lado da barra rápida mostra o calor; a brasa embaixo dela, e a joia da testa, apagam enquanto a fênix descansa. Com o elmo a visão dentro da lava é mais clara e o fogo não cobre a tela.
- Testado em jogo num cliente pequeno, em mundo de um jogador: dano com e sem elmo, lava, resposta, força por calor, sopro frio, quente e azul, lobo domado, morte com renascimento e a segunda morte dentro do intervalo, desenho no corpo, no inventário, na mão e no chão. Testes novos para as regras e o modelo.
- Não testado: servidor dedicado, outro jogador na partida, Angelica/shaders, som ouvido no jogo e o pack completo. Nome CR-47 mantido; identificar pelo SHA-256.


## CR-47 — 25/12/2026 (Armadura da Terra em estilo anime)

- **Visual**: peitoral novo, feito da mesma rocha, ouro e cristal do Guardião da Terra, com contorno de tinta, runas que brilham, cristais nos ombros e nas costas, manoplas e quatro placas flutuantes. Tudo é desenhado por código com a textura que o Guardião já tem, sem imagem nova no JAR.
- **Mais forte**: segura 80% do dano (era 70%), com prioridade própria no cálculo do Forge, para multiplicar com as outras peças em vez de somar até a imunidade. Mais 10 corações, conserta-se sozinha e nunca quebra.
- **Placas de pedra** (4): cada golpe de 2 ou mais quebra uma, que segura 60% dele e devolve estilhaços (8) a até 5 blocos. Uma volta a cada 5 segundos. Com uma de pé, nada empurra quem a usa.
- **Punhos da Montanha**, de mão vazia: mais 12 de dano (era 4). O terceiro soco seguido causa mais 26 e uma onda de 14 em volta. Os dois primeiros empurram pouco, para dar tempo do terceiro; correndo, o soco continua jogando longe.
- **Mergulho**: no ar, a 3 blocos ou mais do chão, olhar para baixo e agachar. Cai como um meteoro sem ferir quem mergulha, com 12 a 60 de dano conforme a queda.
- **Coração da Montanha**: um golpe mortal não mata. A vida volta à metade, as placas voltam e a armadura arde por 10 segundos, com metade do dano recebido e 50% a mais nos golpes. Descansa por 2 minutos, contados no item e no jogador, então um segundo peitoral não salva de novo. Não vale para a queda no vazio.
- As ondas só ferem monstros, quem está atacando o jogador e, com PVP ligado, outros jogadores. Animais, aldeões e invocações do próprio jogador ficam de fora.
- Compêndio e dica do item atualizados em português e inglês. A dica mostra as placas e o descanso do coração.
- Testado em jogo num cliente pequeno, em mundo de um jogador: dano dos três socos e da onda, vaca poupada, as quatro placas gastas uma a uma, estilhaços, vida e firmeza que saem com a peça, golpe de 4.000 que não mata, dano reduzido enquanto arde, segundo peitoral que não salva de novo, mergulho de 20 blocos sem ferir, visual de quatro lados, agachado, com espada na mão, no inventário e no Compêndio. Testes novos para as regras e o modelo.
- Não testado: servidor dedicado, outro jogador na partida, PVP, Angelica/shaders, mods que trocam o modelo do jogador e o pack completo.

## CR-47 — 25/12/2026 (Botas do Ender: modelo de anime e poderes do Guardião)

- **Visual**: placas de obsidiana, garras de osso, pele de vazio com as estrelas do End e uma asa em cada tornozelo, que abre ao correr, cair ou andar no teto. Tudo desenhado por código com texturas do próprio jogo; `ender_1.png` saiu do JAR. O item também aparece como o par em 3D.
- **Atributos**: absorvem 30% do dano (antes 0), 40% mais velocidade, metade dos empurrões, salto mais alto e sobem um bloco sem pular. Gastam um quinto do que gastavam. A redução tem prioridade própria (4), então multiplica com as outras peças em vez de somar até a imunidade.
- **Passo Sombrio**: saltar no ar, ou a tecla nova (G), atravessa até 16 blocos na direção do olhar. A garra fere em 28 os monstros do caminho. Pausa de 1 segundo; matar libera na hora. Paredes o detêm. Com voo ligado, só a tecla.
- **Queda do Abismo**: agachar enquanto cai mergulha; de 4 blocos ou mais, o impacto fere em volta (18 a 90, raio de 4 a 9). Nenhuma queda fere quem as usa. Não quebra blocos.
- **Corpo de Vazio**: a cada 7 segundos, o golpe de uma criatura atravessa o jogador, e a próxima garra em 2,5 segundos fere em dobro.
- **Gravidade invertida**: como antes, e agora também no ar. **O vazio devolve**: quem cai do mundo volta ao último lugar firme, a cada 20 segundos.
- A garra e o impacto só ferem monstros, chefes e jogadores com PvP; animais, aldeões, mascotes e terrenos protegidos de outros ficam de fora.
- **Defeito antigo**: um jogador de cabeça para baixo era desenhado no lugar errado quando a câmera não estava nos olhos dele, e a câmera girava junto. Corrigido.
- Testado em jogo num cliente pequeno, em mundo de um jogador: dano, absorção sozinhas e com o peitoral da Terra, cada poder, inventário e atributos ao tirar as botas. Testes novos para as regras e o modelo.
- Não testado: servidor dedicado, outro jogador na partida, Angelica/shaders, som ouvido no jogo e o pack completo.

## CR-47 — 25/12/2026 (Guardião do Ender: os golpes de sempre em estilo anime, magia e ritual)

- **Corpo**: um dragão humanoide de placas de obsidiana, ossos claros e asas com pele de vazio. Pelas fendas do corpo se veem as estrelas do End. Tudo é desenhado por código com texturas que o jogo já tem, sem imagem nova no JAR.
- **O que vem do Guardião antigo**: ele continua entrando no chão, atirando ao longe, investindo contra o alvo, rugindo, se fechando nas asas, aprendendo com o que o fere e se curando quando um enderman o ataca. As Mãos dos Mortos, que tinham ficado fora do jogo, agora existem.
- **Tamanho**: junto com o do Fogo ele é o topo dos Guardiões. O corpo tem 5,8 blocos de altura, e 8,3 na terceira fase. A arena dele tem 28 blocos de raio. Todos os golpes cresceram com ele, e os avisos ficaram mais longos para dar tempo de sair a pé.
- **Memória**: ele guarda o último tipo de golpe que o feriu, e a luz do peito mostra qual é. O mesmo golpe de novo não faz nada e, a partir da quinta repetição, o cura. Ele esquece em 8 segundos ou quando outro tipo o acerta. Magia continua ferindo o dobro.
- **Passo Sombrio** (garra, 11 de dano): afunda no chão e sai atrás do alvo. Virar e bater antes da garra o atordoa por 3,5 segundos, recebendo 25% a mais.
- **Asas do Vazio** (3 ou 5 crescentes, 8 cada) e **Pérolas do Exílio** (4 ou 6, 7 cada, e jogam quem acertam para outro lugar): Refletir devolve os dois. As crescentes têm 9 blocos de largura, passam rente ao chão e podem ser puladas.
- **Buraco Negro** (4,5 segundos, alcance de 24 blocos): uma esfera negra com anel de luz, disco de pinceladas que gira mais rápido por dentro, a luz do disco dobrada por cima e por baixo, raios e tinta em volta. Puxa quem está perto, com a vida e a mana, e estoura no fim (9). Três magias que o firam o fazem desabar e o atordoam.
- **Rugido do Outro Mundo** (4, a até 18 blocos): cega, silencia e empurra. Um bloco no caminho protege; Visão Verdadeira evita a cegueira.
- **Casulo de Asas**: devolve magias e estoura no fim (7). Dissipar abre as asas e o atordoa.
- **Investida do Vazio** (1 ou 3 passadas, 15 cada): o caminho aparece antes no chão. No fim as garras ficam presas por 1,7 segundo. Matar um jogador com ela o cura em 200.
- **Mãos dos Mortos** (3 ou 5, 7 cada): prendem quem está no chão e não alcançam quem está no ar.
- **Segunda fase**, com metade da vida: **Olho do Fim**, três olhares. Quem estiver olhando quando ele se abre leva 13, perde um quarto da mana e fica cego. Virar o rosto basta; Refletir devolve o olhar e o atordoa.
- **Garras do Abismo** (segunda fase, três vezes, 18 cada): cinco rasgos paralelos de 64 blocos, com o caminho marcado antes no chão. **Queda dos Pilares** (18 pilares, 16 cada): cada um cai num círculo marcado e fica de pé por um tempo.
- **Terceira fase**, com um quarto da vida: ele cresce, abre um segundo par de asas e as Mãos dos Mortos ficam gigantes (14). **O Fim de Tudo**: sobe ao centro da arena, puxa todos e drena mana por 6 segundos, e estoura na arena inteira (40). É um buraco negro com mais de 20 blocos de largura, que se fecha sobre si mesmo e fica branco antes de estourar. Ficar atrás de um dos quatro pilares protege; cinco magias que o firam interrompem tudo e o atordoam.
- **Arena que se quebra**: rasgos, pilares, o Buraco Negro e o estouro final abrem valas e crateras de até 3 blocos por golpe, só dentro da barreira do ritual. O terreno volta sozinho alguns segundos depois da luta. Nada cai como item, e baús, máquinas, árvores e terrenos protegidos ficam como estão. Com `mobGriefing` desligado nada se quebra. Sempre sobra chão por baixo, para não abrir buraco para o vazio do End.
- **Ritual**: a receita é a mesma. O carvão e o Black Aurem se acendem, e ele sobe de uma poça de vazio, dentro da mesma barreira dos outros Guardiões. Quebrar o carvão antes do fim cancela e devolve as oferendas. Aparição de 5,8 segundos e morte de 6,7 segundos.
- Vida (490), armadura (16), limite de 7 por golpe e prêmios não mudaram. O intervalo entre dois golpes que contam é de 1,1 segundo, ou 0,8 com ele atordoado.
- Dez sons novos, feitos por `tools/guardians/ender_sounds.py`. O corpo vem de `tools/guardians/ender_guardian.py`. Valem as opções `Guardian_Screen_Effects` e `Slash_Impact_Frames`.
- Compêndio: a página conta como ele luta e a resposta para cada golpe, em português e inglês.
- Testado em jogo num cliente pequeno, em mundo de um jogador: dano de cada golpe nas duas fases, Refletir contra crescentes, pérolas e olhar, garra interrompida com espada, três magias de verdade contra o Buraco Negro, Dissipar no Casulo, Visão Verdadeira e bloco no caminho do Rugido, Mãos desviadas no ar, rosto virado para o Olho, memória, cura e esquecimento, enderman que o ataca, ritual completo e cancelado, Guardião preso na arena, gravar e reler a segunda e a terceira fase, dano dos golpes gigantes, pilar que protege do Fim de Tudo, cinco magias que o interrompem, terreno do End que volta igual depois da luta (raio de 28), crescentes puladas nas duas fases, luta com a inteligência dele ligada (quatro trechos, de 180, 120, 60 e 20 segundos, os dois últimos até a morte), prêmios, página do Compêndio, partículas mínimas e o disfarce da Caixa de Ilusões, que continua com o visual antigo. Testes novos para as regras, as poses, as asas e o modelo.
- Não testado: uma luta inteira sem interrupção (com magias fracas ela passa de 5 minutos), servidor dedicado, outro jogador na partida, Angelica/shaders, som ouvido no jogo e o pack completo. O equilíbrio com armas e magias do pack precisa de jogadores. Nome CR-47 mantido; identificar pelo SHA-256.

## CR-47 — 25/12/2026 (Raio, Explosão e Escavar sem limite de conjurações)

- O limite de 3 conjurações a cada 10 segundos, compartilhado por Raio, Explosão e Escavar, foi retirado, com a mensagem "3/3: aguarde".
- Continuam como estavam: raios e explosões seguidos do mesmo conjurador se juntam num só, um raio por bloco em cada tick, Zonas dessas magias pulsam a cada 1,5 segundo e Ondas têm no máximo 3 pulsos.
- Dano, custo de mana e exaustão não mudaram. O Compêndio foi atualizado em português e inglês.

## CR-47 — 25/12/2026 (Guardião do Fogo: calor, golpes de anime, ritual e morte)

- **Corpo**: a fornalha antiga continua, com rabo de fogo, orelhas e punhos grandes, agora em basalto, ouro e rocha derretida, com chamas desenhadas em código. Não há textura nova: ele usa ícones de blocos do próprio jogo.
- **Calor** (10 pontos): cada magia tira 1, terra e gelo 1,5, água 3, espada e vento meio. Sem calor ele apaga e vira pedra por 5,5 segundos: a armadura cai de 17 para 6 e ele recebe 50% a mais, ou o dobro com gelo. Enquanto arde, o gelo fere só um terço, como antes. Fogo continua curando, e agora também o acende de volta. A cada vez que é apagado ele volta com 2 pontos a mais, até 18.
- **Golpes**, todos vindos da luta antiga: Setas do Purgatório (7, ou 12 na segunda fase; Refletir devolve), Garras da Fornalha (três golpes e uma lâmina de fogo no chão), Sopro do Inferno (água na garganta o corta e o atordoa), Mergulho da Fênix (nada por baixo do chão; Escavar perto dele ou três golpes o tiram de lá), Marca da Forja (gasta a armadura do jogador; refletida, derrete a dele) e Chuva de Fogo (cada pedra avisa onde cai e deixa o chão queimando).
- **Segunda fase**, com metade da vida: ele morre como carvão e renasce em fogo azul, com asas. O fogo azul fere quem tem resistência a fogo. Ganha o Pequeno Sol: cinco colunas se erguem e só a sombra delas protege; magias o enfraquecem, e a água é a melhor.
- **Um dos dois Bosses mais fortes, com o Ender**: corpo 50% maior (6,3 blocos), arena de 28 blocos de raio em vez de 18, e golpes com alcance uns 50% maior. A vida subiu de 250 para 400 e as pausas entre os golpes ficaram menores.
- **Boss do fim**: três ataques gigantes. Erupção da Fornalha (oito braços de fogo até a borda, 17 de dano, 2 a 4 vezes seguidas, sempre onde o chão estava inteiro). Voo da Grande Fênix, a partir da segunda fase (cruza a arena 3 ou 4 vezes por uma faixa marcada antes, 18 de dano; água em pleno voo o derruba). Supernova, só na terceira (puxa todos por 7 segundos e explode com 36 de perto e 15 de longe; 7 pontos de magia a apagam, e a água vale 3).
- **Terceira fase, a Estrela Branca**, com 30% da vida: ele cresce, ganha uma coroa e quatro asas de fogo branco, e pedras em chamas caem o tempo todo.
- **Efeitos**: o Pequeno Sol e a Supernova têm superfície que se move, laços de fogo e coroa de raios; a Supernova ganha um disco girando em volta e corta o céu com luz antes de explodir. O sopro abre anéis de pressão.
- **A arena se quebra e volta**: os ataques grandes abrem valas e crateras só dentro da barreira do ritual, e todo o terreno retorna quando a luta acaba (peça comum `ArenaGround`, do Guardião da Terra). Sem ritual, nenhum golpe novo quebra blocos.
- **Ritual**: a mesma receita, no Nether. Os traços de ouro se acendem, e quebrar um deles antes do fim cancela e devolve a essência. A luta acontece na mesma barreira dos outros Guardiões. A lava em volta continua virando netherrack.
- **Morte**: ele se desfaz em carvão e uma fênix sobe do que sobrou.
- **Defeito antigo**: a fraqueza à água nunca valia para a magia de água dos jogadores, só para afogamento comum. Agora vale, com dano em dobro.
- A lava também o alimenta, mas quatro vezes mais devagar que uma magia de fogo.
- Armadura enquanto arde, limite de 7 por golpe antes dos multiplicadores e prêmios não mudaram. O intervalo entre dois golpes que contam é de 1,1 segundo, ou 0,8 com ele atordoado.
- 21 sons novos, feitos por `tools/guardians/fire_sounds.py`. Valem as opções `Guardian_Screen_Effects` e `Slash_Impact_Frames`.
- Compêndio: a página explica o calor, cada golpe e a resposta de magia, em português e inglês.
- Testado em jogo num cliente pequeno, em mundo de um jogador: dano de cada golpe, magia de água e de fogo de verdade, apagar e reacender, gelo na pedra, água no sopro, Escavar e três golpes no mergulho, Refletir contra a Marca e as setas, resistência a fogo nas duas fases, sombra e enfraquecimento do Pequeno Sol, ritual no Nether completo e cancelado, gravar e reler o calor e a arena, uma luta inteira com as três fases e a inteligência dele ligada, os três ataques gigantes com e sem resposta, o terreno todo de volta depois de uma luta no Nether, conquista, página do Compêndio e partículas mínimas. Testes novos para as regras e o corpo.

# Alterações de manutenção do AM2.5 LE

## CR-47 — 26/12/2026 (o cenário do Orathion)

- **Dimensão nova**, só para a luta final: `OrathionDimensionID` em `AM2.cfg`, padrão -90, igual no servidor e em todos os clientes. Se outro mod já usar o número, o log avisa e o lugar fica fechado, sem derrubar o jogo.
- **Arena** de obsidiana e pedra do End, com 90 blocos de largura, veias de mana que brilham e um círculo dourado desenhado em código, que some onde o chão quebrar. Em volta há ilhas com torres em ruínas (dá para subir por dentro), uma biblioteca destruída, livros gigantes e pedras para pular entre eles.
- **Céu** pintado em código: nebulosa, estrelas, planetas mortos, mar de nuvens e ilhas distantes que aparecem com qualquer distância de visão. `OrathionSky.setMood` deixa tudo vermelho para a cena final.
- **Um lugar por grupo**: a mesma arena se repete a cada 2048 blocos, e quem entra recebe uma vazia e refeita.
- **Regras**: ninguém quebra nem coloca blocos, nada nasce sozinho, quem chega fica 5 s sem levar dano, cair tira 20% da vida e devolve ao disco. Quem morre renasce de onde veio, com os itens lá. Quem sai do jogo e volta sem ninguém na arena vai para casa.
- `/orathion ir`, `sair` e `refazer` (operadores) visitam o lugar sem o ritual.
- Bloco novo: Obsidiana com Veias de Mana, sem receita. O ritual, o Orathion e a luta não fazem parte desta mudança.

## CR-47 — 25/12/2026 (sons novos dos dez Guardiões, feitos de gravações)

- Todos os sons dos dez Guardiões foram refeitos com gravações de verdade: feras, trovões, explosões, pedra, gelo, água, vento, fogo, madeira, sinos e cordas, mais graves, ao contrário e em camadas. Os momentos de cada golpe continuam onde estavam. São mais altos e guardam mais do que um alto-falante de celular consegue tocar.
- Os sons que mais se repetem (dor, voz de espera, golpes curtos) têm duas ou três versões, e o jogo sorteia uma.
- **Voz dos Guardiões**: o som de espera, de dor e de morte só alcançava 16 blocos e quase sumia na borda da arena. Agora alcança 64 em todos os dez.
- As armaduras de Guardião e a do Arquimago usam alguns desses sons, então elas também mudam.
- As gravações são de domínio público (CC0), renderizadas pelo earshot. Fontes em `tools/guardians/recorded.md`, receitas em `tools/guardians/*_sounds.py`, o que elas dividem em `recorded.py`.
- O JAR cresce uns 2 MB. Medido por números e aberto num cliente pequeno; não ouvido em jogo.

## CR-47 — 25/12/2026 (JAR menor, etapas 2 e 3)

- O JAR caiu de 45,2 para uns 26,3 MB, já com os dez chefes novos.
- **Saiu o que ninguém mais usava**: dez sons antigos (os ataques de antes dos Guardiões do Raio, do Fogo e do Inverno, o ataque da vaca infernal e o aviso de magia liberada) e a imagem `lightning_sigil`, que o raio novo substituiu. O Playground não usa nenhum deles. Um teste confere que todo som tem arquivo e todo arquivo tem som.
- **Círculos de conjuração**: os 13 arquivos tinham os mesmos cubos. Agora há um só (`geometry.mesh`), e cada variante guarda onde fica cada face na sua imagem (`.uv`). O desenho é idêntico.
- **Efeito Psychedelic em código**: a névoa colorida é calculada quando a fase começa, e a teia é desenhada em 3D. As duas agora se movem. São parecidas com as imagens de antes, não iguais, e cobrem a tela inteira em qualquer escala de interface. Saíram 12 imagens.
- **Menos cores**: ícones de magia, prévias da bússola, partículas, telas, alguns blocos e as imagens de dentro dos modelos passaram para 256 cores quando a diferença é pequena. Os quatro fundos da árvore de habilidades viraram JPEG (`SkillTree_*.jpg`); um pacote de recursos que troque o `.png` antigo precisa do nome novo.
- **Sons mais comprimidos**: os dos chefes novos foram gerados de novo pelos mesmos scripts, direto na qualidade final. Os demais foram recomprimidos, com a mesma duração, a não ser por poucos milésimos de segundo no fim de alguns.
- Asas, escudo, corte, arsenal, Passagem Arcana e os corpos e efeitos dos chefes não perderam cor. Os sons das asas também não mudaram.
- `tools/shrink_assets.py` faz o mesmo com arquivos novos. Rodar de novo não muda o que já foi reduzido.
- Testado num cliente pequeno, com fotos da mesma cena antes e depois: ícones, árvore, prévias, os 11 raios contínuos, os círculos e o Psychedelic. Não testado: pack completo, Angelica, servidor dedicado e os sons ouvidos em jogo.

## CR-47 — 25/12/2026 (Armadura do Arquimago em estilo anime: a soma das quatro)

- **Visual**: quatro modelos novos. Porcelana branca, ouro e pano da noite estrelada: coroa de fênix com penas, peitoral com a pedra da Terra, ombreiras de três camadas, manoplas, capa de duas caudas que voa com a corrida, saia e grevas com asas de Ender. Quatro pedras flutuam em volta (fogo, terra, água e fim), e com o conjunto completo há um círculo mágico nas costas. São 187 caixas escritas por `tools/armor/archmage_armor.py` e uma textura de 3,5 KB. Ícones novos de `tools/armor/archmage_icons.py`.
- **Cada peça tem todos os poderes da peça de Guardião de que é feita**: o capuz os do elmo do Fogo, as vestes os da armadura da Terra, as calças os dos Orbes de Água e as botas os das Botas do Ender. Os três que cancelam a morte agem um de cada vez.
- **E mais**: capuz com visão noturna; vestes com 2 de absorção por segundo até 60 (era 1 até 38) e nada empurra; calças que baixam a mana das magias em 20% e a fadiga em 40%; botas com 50% mais velocidade e voo ao segurar pular. Como o voo usa o pulo, o Passo Sombrio delas sai só na tecla dele.
- **Atributos**: o conjunto segura 96% do dano (era 90%) e não se gasta. Cada peça sozinha segura mais que a de Guardião de que é feita: capuz 40%, vestes 82%, calças 45%, botas 35%, multiplicando entre si. Se quebrasse no golpe mortal, não poderia impedi-lo.
- **Conjunto completo**: magias 35% mais fortes (era 10%), duração 2,5 vezes (era 2), mana de volta em 35% do tempo (era 50%). Lançar ao céu continua.
- **Magia Suprema**: cada magia acende uma pedra; com as quatro acesas, as magias causam o dobro de dano por 6 segundos.
- **Domínio do Arquimago** (tecla H): o chão vira o céu da noite, 14 blocos em volta, por 10 segundos. A cada 0,6 segundo uma pedra golpeia os inimigos (12 mais 4% da vida, até 40; nos Guardiões, só 12). Dentro dele o mago recebe metade do dano e recupera mana. Descansa 1 minuto. As pedras acesas e o descanso aparecem sobre a barra de mana.
- **Defeito antigo**: qualquer criatura ferida ficava com resistência a empurrão de -1 ou 1 gravada, um golpe sim e outro não. Retirado; jogadores que já tinham o valor errado o recuperam ao entrar.
- Saíram os modelos antigos das Antenas, dos Orbes e do peitoral, que só o Arquimago ainda usava.
- Compêndio e dicas em português e inglês.
- Testado em jogo num cliente pequeno, em mundo de um jogador: cada peça sozinha, as quatro juntas, golpes de 100, socos, três golpes mortais seguidos, Magia Suprema, Domínio e o descanso dele, defeito do empurrão. Não testado: servidor dedicado, outro jogador, PvP, Angelica/shaders, som ouvido no jogo e o pack completo. Nome CR-47 mantido; identificar pelo SHA-256.

## CR-47 — 25/12/2026 (Orbes de Água: a perneira do Guardião da Água em estilo anime)

- **Visual**: calça de água funda, joelhos e fivela de ouro, cinto de duas cordas de água trançadas, um casaco de correntes que voa com a corrida e cinco Gotas girando em volta. Tudo é desenhado por código, sem imagem nova. O ícone, o item na mão e no chão usam o mesmo desenho.
- **Proteção**: segura 40% do dano que uma armadura segura (antes, nada), dá 5 corações a mais, gasta metade da durabilidade e não gasta com fogo. A conta dela multiplica a das outras peças em vez de somar, para ninguém chegar à imunidade.
- **Cinco Gotas**: cada golpe gasta uma e passa pela metade. Uma volta a cada 4 segundos, ou 1,75 na água e na chuva. Quando a última acaba, fica uma cópia falsa que atrai os monstros (uma a cada 15 segundos). As Gotas aparecem ao lado da barra de itens.
- **Passo da Maré**: pular correndo e agachar no ar. Uma onda leva o jogador uns 10 blocos, nada o acerta por 0,6 segundo, e quem está no caminho leva 16 e é arrastado. Gasta uma Gota.
- **Corpo d'Água**: o golpe que mataria não mata. O jogador fica com 40% da vida, as cinco Gotas de volta, 2,5 segundos sem levar dano e invisível, e duas cópias falsas. Descansa 2 minutos. O vazio e o comando de matar continuam matando.
- **Cópias falsas**: duram 8 segundos ou 3 golpes e estouram com 14 de dano e lentidão. Chefes não são enganados. Animais, aldeões, bichos domados, invocações, aliados e terrenos protegidos ficam de fora dos golpes.
- **Água**: andar sobre água parada (agachar mergulha), enxergar e minerar dentro dela, apagar o fogo do corpo, recuperar vida quando molhado e 30% menos mana em magias que têm água. Respirar e não ser empurrado continuam.
- Compêndio e dicas do item em português e inglês.
- Testado em jogo num cliente pequeno, em mundo de um jogador: Gotas, volta delas, golpe mortal, cópias, Passo da Maré com zumbis, andar, mergulhar e subir da água, desconto de mana, ícone e barra. Não testado: servidor dedicado, outro jogador, Angelica/shaders, som ouvido no jogo e o pack completo. Nome CR-47 mantido; identificar pelo SHA-256.

## CR-47 — 25/12/2026 (Elmo do Guardião do Fogo: visual de anime, fornalha, sopro e renascimento)

- **Visual**: as antigas Antenas viraram um elmo inteiro, com o rosto do Guardião como máscara de guerra: basalto, laca vermelha, crista de ouro, presas, chifres e uma juba de chamas que reage à corrida. Tudo desenhado por código com texturas do próprio jogo, sem imagem nova no JAR. O id do item (`fire_ears`) e a receita do capuz do Arquimago não mudaram.
- **Atributos**: absorve 35% de todo dano (antes, nada), mostra 5 de armadura e tem o dobro da durabilidade. A prioridade 3 em `ArmorProperties` faz a absorção multiplicar com a das outras peças, em vez de somar até a imunidade.
- **Fornalha** (0 a 100 de calor): dar golpes, levar golpes e beber fogo aquecem; descanso e água esfriam. Cheia, dá mais 40% de dano em tudo e 90% em fogo, e corta mais 20% do dano recebido.
- **Bebe fogo e lava**: a imunidade continua, e agora cada meio segundo de fogo devolve 1 de vida e 2% da mana.
- **Fogo azul**: ao chegar em 100 e até cair a 40, mais 25% de dano, e o fogo do elmo fere quem tem resistência a fogo, pela metade.
- **Resposta**: quem fere de perto recebe 4 de fogo (8 em azul, 12 como estrela) e queima.
- **Sopro do Inferno**: agachar duas vezes gasta 35 de calor e sopra por 2 segundos, até 11 blocos (14 em azul, 17 como estrela). Não fere aliados, animais domados nem invocações do jogador, e não funciona voando ou na água.
- **Renascer da Fênix**: a morte é cancelada a cada 4 minutos, com metade da vida, efeitos ruins retirados, explosão de 40 em 9 blocos e 12 segundos como estrela branca. O tempo fica no jogador, então trocar de elmo não ajuda. O vazio e `/kill` ainda matam.
- Uma chama ao lado da barra rápida mostra o calor; a brasa embaixo dela, e a joia da testa, apagam enquanto a fênix descansa. Com o elmo a visão dentro da lava é mais clara e o fogo não cobre a tela.
- Testado em jogo num cliente pequeno, em mundo de um jogador: dano com e sem elmo, lava, resposta, força por calor, sopro frio, quente e azul, lobo domado, morte com renascimento e a segunda morte dentro do intervalo, desenho no corpo, no inventário, na mão e no chão. Testes novos para as regras e o modelo.
- Não testado: servidor dedicado, outro jogador na partida, Angelica/shaders, som ouvido no jogo e o pack completo. Nome CR-47 mantido; identificar pelo SHA-256.


## CR-47 — 25/12/2026 (Armadura da Terra em estilo anime)

- **Visual**: peitoral novo, feito da mesma rocha, ouro e cristal do Guardião da Terra, com contorno de tinta, runas que brilham, cristais nos ombros e nas costas, manoplas e quatro placas flutuantes. Tudo é desenhado por código com a textura que o Guardião já tem, sem imagem nova no JAR.
- **Mais forte**: segura 80% do dano (era 70%), com prioridade própria no cálculo do Forge, para multiplicar com as outras peças em vez de somar até a imunidade. Mais 10 corações, conserta-se sozinha e nunca quebra.
- **Placas de pedra** (4): cada golpe de 2 ou mais quebra uma, que segura 60% dele e devolve estilhaços (8) a até 5 blocos. Uma volta a cada 5 segundos. Com uma de pé, nada empurra quem a usa.
- **Punhos da Montanha**, de mão vazia: mais 12 de dano (era 4). O terceiro soco seguido causa mais 26 e uma onda de 14 em volta. Os dois primeiros empurram pouco, para dar tempo do terceiro; correndo, o soco continua jogando longe.
- **Mergulho**: no ar, a 3 blocos ou mais do chão, olhar para baixo e agachar. Cai como um meteoro sem ferir quem mergulha, com 12 a 60 de dano conforme a queda.
- **Coração da Montanha**: um golpe mortal não mata. A vida volta à metade, as placas voltam e a armadura arde por 10 segundos, com metade do dano recebido e 50% a mais nos golpes. Descansa por 2 minutos, contados no item e no jogador, então um segundo peitoral não salva de novo. Não vale para a queda no vazio.
- As ondas só ferem monstros, quem está atacando o jogador e, com PVP ligado, outros jogadores. Animais, aldeões e invocações do próprio jogador ficam de fora.
- Compêndio e dica do item atualizados em português e inglês. A dica mostra as placas e o descanso do coração.
- Testado em jogo num cliente pequeno, em mundo de um jogador: dano dos três socos e da onda, vaca poupada, as quatro placas gastas uma a uma, estilhaços, vida e firmeza que saem com a peça, golpe de 4.000 que não mata, dano reduzido enquanto arde, segundo peitoral que não salva de novo, mergulho de 20 blocos sem ferir, visual de quatro lados, agachado, com espada na mão, no inventário e no Compêndio. Testes novos para as regras e o modelo.
- Não testado: servidor dedicado, outro jogador na partida, PVP, Angelica/shaders, mods que trocam o modelo do jogador e o pack completo.

## CR-47 — 25/12/2026 (Botas do Ender: modelo de anime e poderes do Guardião)

- **Visual**: placas de obsidiana, garras de osso, pele de vazio com as estrelas do End e uma asa em cada tornozelo, que abre ao correr, cair ou andar no teto. Tudo desenhado por código com texturas do próprio jogo; `ender_1.png` saiu do JAR. O item também aparece como o par em 3D.
- **Atributos**: absorvem 30% do dano (antes 0), 40% mais velocidade, metade dos empurrões, salto mais alto e sobem um bloco sem pular. Gastam um quinto do que gastavam. A redução tem prioridade própria (4), então multiplica com as outras peças em vez de somar até a imunidade.
- **Passo Sombrio**: saltar no ar, ou a tecla nova (G), atravessa até 16 blocos na direção do olhar. A garra fere em 28 os monstros do caminho. Pausa de 1 segundo; matar libera na hora. Paredes o detêm. Com voo ligado, só a tecla.
- **Queda do Abismo**: agachar enquanto cai mergulha; de 4 blocos ou mais, o impacto fere em volta (18 a 90, raio de 4 a 9). Nenhuma queda fere quem as usa. Não quebra blocos.
- **Corpo de Vazio**: a cada 7 segundos, o golpe de uma criatura atravessa o jogador, e a próxima garra em 2,5 segundos fere em dobro.
- **Gravidade invertida**: como antes, e agora também no ar. **O vazio devolve**: quem cai do mundo volta ao último lugar firme, a cada 20 segundos.
- A garra e o impacto só ferem monstros, chefes e jogadores com PvP; animais, aldeões, mascotes e terrenos protegidos de outros ficam de fora.
- **Defeito antigo**: um jogador de cabeça para baixo era desenhado no lugar errado quando a câmera não estava nos olhos dele, e a câmera girava junto. Corrigido.
- Testado em jogo num cliente pequeno, em mundo de um jogador: dano, absorção sozinhas e com o peitoral da Terra, cada poder, inventário e atributos ao tirar as botas. Testes novos para as regras e o modelo.
- Não testado: servidor dedicado, outro jogador na partida, Angelica/shaders, som ouvido no jogo e o pack completo.

## CR-47 — 25/12/2026 (Guardião do Ender: os golpes de sempre em estilo anime, magia e ritual)

- **Corpo**: um dragão humanoide de placas de obsidiana, ossos claros e asas com pele de vazio. Pelas fendas do corpo se veem as estrelas do End. Tudo é desenhado por código com texturas que o jogo já tem, sem imagem nova no JAR.
- **O que vem do Guardião antigo**: ele continua entrando no chão, atirando ao longe, investindo contra o alvo, rugindo, se fechando nas asas, aprendendo com o que o fere e se curando quando um enderman o ataca. As Mãos dos Mortos, que tinham ficado fora do jogo, agora existem.
- **Tamanho**: junto com o do Fogo ele é o topo dos Guardiões. O corpo tem 5,8 blocos de altura, e 8,3 na terceira fase. A arena dele tem 28 blocos de raio. Todos os golpes cresceram com ele, e os avisos ficaram mais longos para dar tempo de sair a pé.
- **Memória**: ele guarda o último tipo de golpe que o feriu, e a luz do peito mostra qual é. O mesmo golpe de novo não faz nada e, a partir da quinta repetição, o cura. Ele esquece em 8 segundos ou quando outro tipo o acerta. Magia continua ferindo o dobro.
- **Passo Sombrio** (garra, 11 de dano): afunda no chão e sai atrás do alvo. Virar e bater antes da garra o atordoa por 3,5 segundos, recebendo 25% a mais.
- **Asas do Vazio** (3 ou 5 crescentes, 8 cada) e **Pérolas do Exílio** (4 ou 6, 7 cada, e jogam quem acertam para outro lugar): Refletir devolve os dois. As crescentes têm 9 blocos de largura, passam rente ao chão e podem ser puladas.
- **Buraco Negro** (4,5 segundos, alcance de 24 blocos): uma esfera negra com anel de luz, disco de pinceladas que gira mais rápido por dentro, a luz do disco dobrada por cima e por baixo, raios e tinta em volta. Puxa quem está perto, com a vida e a mana, e estoura no fim (9). Três magias que o firam o fazem desabar e o atordoam.
- **Rugido do Outro Mundo** (4, a até 18 blocos): cega, silencia e empurra. Um bloco no caminho protege; Visão Verdadeira evita a cegueira.
- **Casulo de Asas**: devolve magias e estoura no fim (7). Dissipar abre as asas e o atordoa.
- **Investida do Vazio** (1 ou 3 passadas, 15 cada): o caminho aparece antes no chão. No fim as garras ficam presas por 1,7 segundo. Matar um jogador com ela o cura em 200.
- **Mãos dos Mortos** (3 ou 5, 7 cada): prendem quem está no chão e não alcançam quem está no ar.
- **Segunda fase**, com metade da vida: **Olho do Fim**, três olhares. Quem estiver olhando quando ele se abre leva 13, perde um quarto da mana e fica cego. Virar o rosto basta; Refletir devolve o olhar e o atordoa.
- **Garras do Abismo** (segunda fase, três vezes, 18 cada): cinco rasgos paralelos de 64 blocos, com o caminho marcado antes no chão. **Queda dos Pilares** (18 pilares, 16 cada): cada um cai num círculo marcado e fica de pé por um tempo.
- **Terceira fase**, com um quarto da vida: ele cresce, abre um segundo par de asas e as Mãos dos Mortos ficam gigantes (14). **O Fim de Tudo**: sobe ao centro da arena, puxa todos e drena mana por 6 segundos, e estoura na arena inteira (40). É um buraco negro com mais de 20 blocos de largura, que se fecha sobre si mesmo e fica branco antes de estourar. Ficar atrás de um dos quatro pilares protege; cinco magias que o firam interrompem tudo e o atordoam.
- **Arena que se quebra**: rasgos, pilares, o Buraco Negro e o estouro final abrem valas e crateras de até 3 blocos por golpe, só dentro da barreira do ritual. O terreno volta sozinho alguns segundos depois da luta. Nada cai como item, e baús, máquinas, árvores e terrenos protegidos ficam como estão. Com `mobGriefing` desligado nada se quebra. Sempre sobra chão por baixo, para não abrir buraco para o vazio do End.
- **Ritual**: a receita é a mesma. O carvão e o Black Aurem se acendem, e ele sobe de uma poça de vazio, dentro da mesma barreira dos outros Guardiões. Quebrar o carvão antes do fim cancela e devolve as oferendas. Aparição de 5,8 segundos e morte de 6,7 segundos.
- Vida (490), armadura (16), limite de 7 por golpe e prêmios não mudaram. O intervalo entre dois golpes que contam é de 1,1 segundo, ou 0,8 com ele atordoado.
- Dez sons novos, feitos por `tools/guardians/ender_sounds.py`. O corpo vem de `tools/guardians/ender_guardian.py`. Valem as opções `Guardian_Screen_Effects` e `Slash_Impact_Frames`.
- Compêndio: a página conta como ele luta e a resposta para cada golpe, em português e inglês.
- Testado em jogo num cliente pequeno, em mundo de um jogador: dano de cada golpe nas duas fases, Refletir contra crescentes, pérolas e olhar, garra interrompida com espada, três magias de verdade contra o Buraco Negro, Dissipar no Casulo, Visão Verdadeira e bloco no caminho do Rugido, Mãos desviadas no ar, rosto virado para o Olho, memória, cura e esquecimento, enderman que o ataca, ritual completo e cancelado, Guardião preso na arena, gravar e reler a segunda e a terceira fase, dano dos golpes gigantes, pilar que protege do Fim de Tudo, cinco magias que o interrompem, terreno do End que volta igual depois da luta (raio de 28), crescentes puladas nas duas fases, luta com a inteligência dele ligada (quatro trechos, de 180, 120, 60 e 20 segundos, os dois últimos até a morte), prêmios, página do Compêndio, partículas mínimas e o disfarce da Caixa de Ilusões, que continua com o visual antigo. Testes novos para as regras, as poses, as asas e o modelo.
- Não testado: uma luta inteira sem interrupção (com magias fracas ela passa de 5 minutos), servidor dedicado, outro jogador na partida, Angelica/shaders, som ouvido no jogo e o pack completo. O equilíbrio com armas e magias do pack precisa de jogadores. Nome CR-47 mantido; identificar pelo SHA-256.

## CR-47 — 25/12/2026 (Raio, Explosão e Escavar sem limite de conjurações)

- O limite de 3 conjurações a cada 10 segundos, compartilhado por Raio, Explosão e Escavar, foi retirado, com a mensagem "3/3: aguarde".
- Continuam como estavam: raios e explosões seguidos do mesmo conjurador se juntam num só, um raio por bloco em cada tick, Zonas dessas magias pulsam a cada 1,5 segundo e Ondas têm no máximo 3 pulsos.
- Dano, custo de mana e exaustão não mudaram. O Compêndio foi atualizado em português e inglês.

## CR-47 — 25/12/2026 (Guardião do Fogo: calor, golpes de anime, ritual e morte)

- **Corpo**: a fornalha antiga continua, com rabo de fogo, orelhas e punhos grandes, agora em basalto, ouro e rocha derretida, com chamas desenhadas em código. Não há textura nova: ele usa ícones de blocos do próprio jogo.
- **Calor** (10 pontos): cada magia tira 1, terra e gelo 1,5, água 3, espada e vento meio. Sem calor ele apaga e vira pedra por 5,5 segundos: a armadura cai de 17 para 6 e ele recebe 50% a mais, ou o dobro com gelo. Enquanto arde, o gelo fere só um terço, como antes. Fogo continua curando, e agora também o acende de volta. A cada vez que é apagado ele volta com 2 pontos a mais, até 18.
- **Golpes**, todos vindos da luta antiga: Setas do Purgatório (7, ou 12 na segunda fase; Refletir devolve), Garras da Fornalha (três golpes e uma lâmina de fogo no chão), Sopro do Inferno (água na garganta o corta e o atordoa), Mergulho da Fênix (nada por baixo do chão; Escavar perto dele ou três golpes o tiram de lá), Marca da Forja (gasta a armadura do jogador; refletida, derrete a dele) e Chuva de Fogo (cada pedra avisa onde cai e deixa o chão queimando).
- **Segunda fase**, com metade da vida: ele morre como carvão e renasce em fogo azul, com asas. O fogo azul fere quem tem resistência a fogo. Ganha o Pequeno Sol: cinco colunas se erguem e só a sombra delas protege; magias o enfraquecem, e a água é a melhor.
- **Um dos dois Bosses mais fortes, com o Ender**: corpo 50% maior (6,3 blocos), arena de 28 blocos de raio em vez de 18, e golpes com alcance uns 50% maior. A vida subiu de 250 para 400 e as pausas entre os golpes ficaram menores.
- **Boss do fim**: três ataques gigantes. Erupção da Fornalha (oito braços de fogo até a borda, 17 de dano, 2 a 4 vezes seguidas, sempre onde o chão estava inteiro). Voo da Grande Fênix, a partir da segunda fase (cruza a arena 3 ou 4 vezes por uma faixa marcada antes, 18 de dano; água em pleno voo o derruba). Supernova, só na terceira (puxa todos por 7 segundos e explode com 36 de perto e 15 de longe; 7 pontos de magia a apagam, e a água vale 3).
- **Terceira fase, a Estrela Branca**, com 30% da vida: ele cresce, ganha uma coroa e quatro asas de fogo branco, e pedras em chamas caem o tempo todo.
- **Efeitos**: o Pequeno Sol e a Supernova têm superfície que se move, laços de fogo e coroa de raios; a Supernova ganha um disco girando em volta e corta o céu com luz antes de explodir. O sopro abre anéis de pressão.
- **A arena se quebra e volta**: os ataques grandes abrem valas e crateras só dentro da barreira do ritual, e todo o terreno retorna quando a luta acaba (peça comum `ArenaGround`, do Guardião da Terra). Sem ritual, nenhum golpe novo quebra blocos.
- **Ritual**: a mesma receita, no Nether. Os traços de ouro se acendem, e quebrar um deles antes do fim cancela e devolve a essência. A luta acontece na mesma barreira dos outros Guardiões. A lava em volta continua virando netherrack.
- **Morte**: ele se desfaz em carvão e uma fênix sobe do que sobrou.
- **Defeito antigo**: a fraqueza à água nunca valia para a magia de água dos jogadores, só para afogamento comum. Agora vale, com dano em dobro.
- A lava também o alimenta, mas quatro vezes mais devagar que uma magia de fogo.
- Armadura enquanto arde, limite de 7 por golpe antes dos multiplicadores e prêmios não mudaram. O intervalo entre dois golpes que contam é de 1,1 segundo, ou 0,8 com ele atordoado.
- 21 sons novos, feitos por `tools/guardians/fire_sounds.py`. Valem as opções `Guardian_Screen_Effects` e `Slash_Impact_Frames`.
- Compêndio: a página explica o calor, cada golpe e a resposta de magia, em português e inglês.
- Testado em jogo num cliente pequeno, em mundo de um jogador: dano de cada golpe, magia de água e de fogo de verdade, apagar e reacender, gelo na pedra, água no sopro, Escavar e três golpes no mergulho, Refletir contra a Marca e as setas, resistência a fogo nas duas fases, sombra e enfraquecimento do Pequeno Sol, ritual no Nether completo e cancelado, gravar e reler o calor e a arena, uma luta inteira com as três fases e a inteligência dele ligada, os três ataques gigantes com e sem resposta, o terreno todo de volta depois de uma luta no Nether, conquista, página do Compêndio e partículas mínimas. Testes novos para as regras e o corpo.

# Alterações de manutenção do AM2.5 LE

## CR-47 — 25/12/2026 (o corpo do Orathion, o Primeiro Mago)

- Primeira peça do Boss final: a entidade `Orathion` (id 241), com 180 blocos do pé ao alto do elmo. O corpo é liso, fora do estilo de blocos: quatro braços com dedos que dobram, manto aberto para um universo, elmo de seis chifres, cabelo ao vento, um aro de ouro com runas e onze planetas em volta.
- Nove poses que se misturam (parado, agarrar, lançar, apontar, punho, puxar o planeta, no limite, exausto e morrendo), elmo que vira pó, cabeça que segue o jogador mais próximo, e morte com rachaduras de luz.
- O corpo é uma malha guardada na placa de vídeo e dobrada lá mesmo (`OrathionRig`, `OrathionBody`, dois shaders). É a primeira vez que o mod usa shaders: sem suporte, aparece uma versão simples e parada.
- Ele aparece além da distância de visão e segura o próprio chunk enquanto houver jogador a até 512 blocos. `AMChunkLoader` descarta bilhetes de entidade de outra sessão em vez de quebrar ao ler as coordenadas que eles não têm.
- Ainda não luta, não leva dano e não nasce sozinho: ritual, cenas e arena vêm em outras mudanças. Os sons que ele chama chegam com o PR dos sons.
- Revisão: cabelo, elmo, olhos, ombros e pontas de ouro mais lisos, nuca coberta, barra do manto sem manchas, rachaduras da morte em linhas finas, brilho dos olhos sem recorte e o universo do manto sempre preto no fundo. Os movimentos não pulam quando o servidor atrasa, e ele não impede mais de colocar blocos aos seus pés.
- Malha feita por `tools/orathion/build_body.py`. O JAR cresce uns 0,9 MB. Visto num cliente pequeno, com placa de vídeo simulada; o peso num computador de verdade e o Angelica não foram testados.

## CR-47 — 25/12/2026 (sons novos dos dez Guardiões, feitos de gravações)

- Todos os sons dos dez Guardiões foram refeitos com gravações de verdade: feras, trovões, explosões, pedra, gelo, água, vento, fogo, madeira, sinos e cordas, mais graves, ao contrário e em camadas. Os momentos de cada golpe continuam onde estavam. São mais altos e guardam mais do que um alto-falante de celular consegue tocar.
- Os sons que mais se repetem (dor, voz de espera, golpes curtos) têm duas ou três versões, e o jogo sorteia uma.
- **Voz dos Guardiões**: o som de espera, de dor e de morte só alcançava 16 blocos e quase sumia na borda da arena. Agora alcança 64 em todos os dez.
- As armaduras de Guardião e a do Arquimago usam alguns desses sons, então elas também mudam.
- As gravações são de domínio público (CC0), renderizadas pelo earshot. Fontes em `tools/guardians/recorded.md`, receitas em `tools/guardians/*_sounds.py`, o que elas dividem em `recorded.py`.
- O JAR cresce uns 2 MB. Medido por números e aberto num cliente pequeno; não ouvido em jogo.

## CR-47 — 25/12/2026 (JAR menor, etapas 2 e 3)

- O JAR caiu de 45,2 para uns 26,3 MB, já com os dez chefes novos.
- **Saiu o que ninguém mais usava**: dez sons antigos (os ataques de antes dos Guardiões do Raio, do Fogo e do Inverno, o ataque da vaca infernal e o aviso de magia liberada) e a imagem `lightning_sigil`, que o raio novo substituiu. O Playground não usa nenhum deles. Um teste confere que todo som tem arquivo e todo arquivo tem som.
- **Círculos de conjuração**: os 13 arquivos tinham os mesmos cubos. Agora há um só (`geometry.mesh`), e cada variante guarda onde fica cada face na sua imagem (`.uv`). O desenho é idêntico.
- **Efeito Psychedelic em código**: a névoa colorida é calculada quando a fase começa, e a teia é desenhada em 3D. As duas agora se movem. São parecidas com as imagens de antes, não iguais, e cobrem a tela inteira em qualquer escala de interface. Saíram 12 imagens.
- **Menos cores**: ícones de magia, prévias da bússola, partículas, telas, alguns blocos e as imagens de dentro dos modelos passaram para 256 cores quando a diferença é pequena. Os quatro fundos da árvore de habilidades viraram JPEG (`SkillTree_*.jpg`); um pacote de recursos que troque o `.png` antigo precisa do nome novo.
- **Sons mais comprimidos**: os dos chefes novos foram gerados de novo pelos mesmos scripts, direto na qualidade final. Os demais foram recomprimidos, com a mesma duração, a não ser por poucos milésimos de segundo no fim de alguns.
- Asas, escudo, corte, arsenal, Passagem Arcana e os corpos e efeitos dos chefes não perderam cor. Os sons das asas também não mudaram.
- `tools/shrink_assets.py` faz o mesmo com arquivos novos. Rodar de novo não muda o que já foi reduzido.
- Testado num cliente pequeno, com fotos da mesma cena antes e depois: ícones, árvore, prévias, os 11 raios contínuos, os círculos e o Psychedelic. Não testado: pack completo, Angelica, servidor dedicado e os sons ouvidos em jogo.

## CR-47 — 25/12/2026 (Armadura do Arquimago em estilo anime: a soma das quatro)

- **Visual**: quatro modelos novos. Porcelana branca, ouro e pano da noite estrelada: coroa de fênix com penas, peitoral com a pedra da Terra, ombreiras de três camadas, manoplas, capa de duas caudas que voa com a corrida, saia e grevas com asas de Ender. Quatro pedras flutuam em volta (fogo, terra, água e fim), e com o conjunto completo há um círculo mágico nas costas. São 187 caixas escritas por `tools/armor/archmage_armor.py` e uma textura de 3,5 KB. Ícones novos de `tools/armor/archmage_icons.py`.
- **Cada peça tem todos os poderes da peça de Guardião de que é feita**: o capuz os do elmo do Fogo, as vestes os da armadura da Terra, as calças os dos Orbes de Água e as botas os das Botas do Ender. Os três que cancelam a morte agem um de cada vez.
- **E mais**: capuz com visão noturna; vestes com 2 de absorção por segundo até 60 (era 1 até 38) e nada empurra; calças que baixam a mana das magias em 20% e a fadiga em 40%; botas com 50% mais velocidade e voo ao segurar pular. Como o voo usa o pulo, o Passo Sombrio delas sai só na tecla dele.
- **Atributos**: o conjunto segura 96% do dano (era 90%) e não se gasta. Cada peça sozinha segura mais que a de Guardião de que é feita: capuz 40%, vestes 82%, calças 45%, botas 35%, multiplicando entre si. Se quebrasse no golpe mortal, não poderia impedi-lo.
- **Conjunto completo**: magias 35% mais fortes (era 10%), duração 2,5 vezes (era 2), mana de volta em 35% do tempo (era 50%). Lançar ao céu continua.
- **Magia Suprema**: cada magia acende uma pedra; com as quatro acesas, as magias causam o dobro de dano por 6 segundos.
- **Domínio do Arquimago** (tecla H): o chão vira o céu da noite, 14 blocos em volta, por 10 segundos. A cada 0,6 segundo uma pedra golpeia os inimigos (12 mais 4% da vida, até 40; nos Guardiões, só 12). Dentro dele o mago recebe metade do dano e recupera mana. Descansa 1 minuto. As pedras acesas e o descanso aparecem sobre a barra de mana.
- **Defeito antigo**: qualquer criatura ferida ficava com resistência a empurrão de -1 ou 1 gravada, um golpe sim e outro não. Retirado; jogadores que já tinham o valor errado o recuperam ao entrar.
- Saíram os modelos antigos das Antenas, dos Orbes e do peitoral, que só o Arquimago ainda usava.
- Compêndio e dicas em português e inglês.
- Testado em jogo num cliente pequeno, em mundo de um jogador: cada peça sozinha, as quatro juntas, golpes de 100, socos, três golpes mortais seguidos, Magia Suprema, Domínio e o descanso dele, defeito do empurrão. Não testado: servidor dedicado, outro jogador, PvP, Angelica/shaders, som ouvido no jogo e o pack completo. Nome CR-47 mantido; identificar pelo SHA-256.

## CR-47 — 25/12/2026 (Orbes de Água: a perneira do Guardião da Água em estilo anime)

- **Visual**: calça de água funda, joelhos e fivela de ouro, cinto de duas cordas de água trançadas, um casaco de correntes que voa com a corrida e cinco Gotas girando em volta. Tudo é desenhado por código, sem imagem nova. O ícone, o item na mão e no chão usam o mesmo desenho.
- **Proteção**: segura 40% do dano que uma armadura segura (antes, nada), dá 5 corações a mais, gasta metade da durabilidade e não gasta com fogo. A conta dela multiplica a das outras peças em vez de somar, para ninguém chegar à imunidade.
- **Cinco Gotas**: cada golpe gasta uma e passa pela metade. Uma volta a cada 4 segundos, ou 1,75 na água e na chuva. Quando a última acaba, fica uma cópia falsa que atrai os monstros (uma a cada 15 segundos). As Gotas aparecem ao lado da barra de itens.
- **Passo da Maré**: pular correndo e agachar no ar. Uma onda leva o jogador uns 10 blocos, nada o acerta por 0,6 segundo, e quem está no caminho leva 16 e é arrastado. Gasta uma Gota.
- **Corpo d'Água**: o golpe que mataria não mata. O jogador fica com 40% da vida, as cinco Gotas de volta, 2,5 segundos sem levar dano e invisível, e duas cópias falsas. Descansa 2 minutos. O vazio e o comando de matar continuam matando.
- **Cópias falsas**: duram 8 segundos ou 3 golpes e estouram com 14 de dano e lentidão. Chefes não são enganados. Animais, aldeões, bichos domados, invocações, aliados e terrenos protegidos ficam de fora dos golpes.
- **Água**: andar sobre água parada (agachar mergulha), enxergar e minerar dentro dela, apagar o fogo do corpo, recuperar vida quando molhado e 30% menos mana em magias que têm água. Respirar e não ser empurrado continuam.
- Compêndio e dicas do item em português e inglês.
- Testado em jogo num cliente pequeno, em mundo de um jogador: Gotas, volta delas, golpe mortal, cópias, Passo da Maré com zumbis, andar, mergulhar e subir da água, desconto de mana, ícone e barra. Não testado: servidor dedicado, outro jogador, Angelica/shaders, som ouvido no jogo e o pack completo. Nome CR-47 mantido; identificar pelo SHA-256.

## CR-47 — 25/12/2026 (Elmo do Guardião do Fogo: visual de anime, fornalha, sopro e renascimento)

- **Visual**: as antigas Antenas viraram um elmo inteiro, com o rosto do Guardião como máscara de guerra: basalto, laca vermelha, crista de ouro, presas, chifres e uma juba de chamas que reage à corrida. Tudo desenhado por código com texturas do próprio jogo, sem imagem nova no JAR. O id do item (`fire_ears`) e a receita do capuz do Arquimago não mudaram.
- **Atributos**: absorve 35% de todo dano (antes, nada), mostra 5 de armadura e tem o dobro da durabilidade. A prioridade 3 em `ArmorProperties` faz a absorção multiplicar com a das outras peças, em vez de somar até a imunidade.
- **Fornalha** (0 a 100 de calor): dar golpes, levar golpes e beber fogo aquecem; descanso e água esfriam. Cheia, dá mais 40% de dano em tudo e 90% em fogo, e corta mais 20% do dano recebido.
- **Bebe fogo e lava**: a imunidade continua, e agora cada meio segundo de fogo devolve 1 de vida e 2% da mana.
- **Fogo azul**: ao chegar em 100 e até cair a 40, mais 25% de dano, e o fogo do elmo fere quem tem resistência a fogo, pela metade.
- **Resposta**: quem fere de perto recebe 4 de fogo (8 em azul, 12 como estrela) e queima.
- **Sopro do Inferno**: agachar duas vezes gasta 35 de calor e sopra por 2 segundos, até 11 blocos (14 em azul, 17 como estrela). Não fere aliados, animais domados nem invocações do jogador, e não funciona voando ou na água.
- **Renascer da Fênix**: a morte é cancelada a cada 4 minutos, com metade da vida, efeitos ruins retirados, explosão de 40 em 9 blocos e 12 segundos como estrela branca. O tempo fica no jogador, então trocar de elmo não ajuda. O vazio e `/kill` ainda matam.
- Uma chama ao lado da barra rápida mostra o calor; a brasa embaixo dela, e a joia da testa, apagam enquanto a fênix descansa. Com o elmo a visão dentro da lava é mais clara e o fogo não cobre a tela.
- Testado em jogo num cliente pequeno, em mundo de um jogador: dano com e sem elmo, lava, resposta, força por calor, sopro frio, quente e azul, lobo domado, morte com renascimento e a segunda morte dentro do intervalo, desenho no corpo, no inventário, na mão e no chão. Testes novos para as regras e o modelo.
- Não testado: servidor dedicado, outro jogador na partida, Angelica/shaders, som ouvido no jogo e o pack completo. Nome CR-47 mantido; identificar pelo SHA-256.


## CR-47 — 25/12/2026 (Armadura da Terra em estilo anime)

- **Visual**: peitoral novo, feito da mesma rocha, ouro e cristal do Guardião da Terra, com contorno de tinta, runas que brilham, cristais nos ombros e nas costas, manoplas e quatro placas flutuantes. Tudo é desenhado por código com a textura que o Guardião já tem, sem imagem nova no JAR.
- **Mais forte**: segura 80% do dano (era 70%), com prioridade própria no cálculo do Forge, para multiplicar com as outras peças em vez de somar até a imunidade. Mais 10 corações, conserta-se sozinha e nunca quebra.
- **Placas de pedra** (4): cada golpe de 2 ou mais quebra uma, que segura 60% dele e devolve estilhaços (8) a até 5 blocos. Uma volta a cada 5 segundos. Com uma de pé, nada empurra quem a usa.
- **Punhos da Montanha**, de mão vazia: mais 12 de dano (era 4). O terceiro soco seguido causa mais 26 e uma onda de 14 em volta. Os dois primeiros empurram pouco, para dar tempo do terceiro; correndo, o soco continua jogando longe.
- **Mergulho**: no ar, a 3 blocos ou mais do chão, olhar para baixo e agachar. Cai como um meteoro sem ferir quem mergulha, com 12 a 60 de dano conforme a queda.
- **Coração da Montanha**: um golpe mortal não mata. A vida volta à metade, as placas voltam e a armadura arde por 10 segundos, com metade do dano recebido e 50% a mais nos golpes. Descansa por 2 minutos, contados no item e no jogador, então um segundo peitoral não salva de novo. Não vale para a queda no vazio.
- As ondas só ferem monstros, quem está atacando o jogador e, com PVP ligado, outros jogadores. Animais, aldeões e invocações do próprio jogador ficam de fora.
- Compêndio e dica do item atualizados em português e inglês. A dica mostra as placas e o descanso do coração.
- Testado em jogo num cliente pequeno, em mundo de um jogador: dano dos três socos e da onda, vaca poupada, as quatro placas gastas uma a uma, estilhaços, vida e firmeza que saem com a peça, golpe de 4.000 que não mata, dano reduzido enquanto arde, segundo peitoral que não salva de novo, mergulho de 20 blocos sem ferir, visual de quatro lados, agachado, com espada na mão, no inventário e no Compêndio. Testes novos para as regras e o modelo.
- Não testado: servidor dedicado, outro jogador na partida, PVP, Angelica/shaders, mods que trocam o modelo do jogador e o pack completo.

## CR-47 — 25/12/2026 (Botas do Ender: modelo de anime e poderes do Guardião)

- **Visual**: placas de obsidiana, garras de osso, pele de vazio com as estrelas do End e uma asa em cada tornozelo, que abre ao correr, cair ou andar no teto. Tudo desenhado por código com texturas do próprio jogo; `ender_1.png` saiu do JAR. O item também aparece como o par em 3D.
- **Atributos**: absorvem 30% do dano (antes 0), 40% mais velocidade, metade dos empurrões, salto mais alto e sobem um bloco sem pular. Gastam um quinto do que gastavam. A redução tem prioridade própria (4), então multiplica com as outras peças em vez de somar até a imunidade.
- **Passo Sombrio**: saltar no ar, ou a tecla nova (G), atravessa até 16 blocos na direção do olhar. A garra fere em 28 os monstros do caminho. Pausa de 1 segundo; matar libera na hora. Paredes o detêm. Com voo ligado, só a tecla.
- **Queda do Abismo**: agachar enquanto cai mergulha; de 4 blocos ou mais, o impacto fere em volta (18 a 90, raio de 4 a 9). Nenhuma queda fere quem as usa. Não quebra blocos.
- **Corpo de Vazio**: a cada 7 segundos, o golpe de uma criatura atravessa o jogador, e a próxima garra em 2,5 segundos fere em dobro.
- **Gravidade invertida**: como antes, e agora também no ar. **O vazio devolve**: quem cai do mundo volta ao último lugar firme, a cada 20 segundos.
- A garra e o impacto só ferem monstros, chefes e jogadores com PvP; animais, aldeões, mascotes e terrenos protegidos de outros ficam de fora.
- **Defeito antigo**: um jogador de cabeça para baixo era desenhado no lugar errado quando a câmera não estava nos olhos dele, e a câmera girava junto. Corrigido.
- Testado em jogo num cliente pequeno, em mundo de um jogador: dano, absorção sozinhas e com o peitoral da Terra, cada poder, inventário e atributos ao tirar as botas. Testes novos para as regras e o modelo.
- Não testado: servidor dedicado, outro jogador na partida, Angelica/shaders, som ouvido no jogo e o pack completo.

## CR-47 — 25/12/2026 (Guardião do Ender: os golpes de sempre em estilo anime, magia e ritual)

- **Corpo**: um dragão humanoide de placas de obsidiana, ossos claros e asas com pele de vazio. Pelas fendas do corpo se veem as estrelas do End. Tudo é desenhado por código com texturas que o jogo já tem, sem imagem nova no JAR.
- **O que vem do Guardião antigo**: ele continua entrando no chão, atirando ao longe, investindo contra o alvo, rugindo, se fechando nas asas, aprendendo com o que o fere e se curando quando um enderman o ataca. As Mãos dos Mortos, que tinham ficado fora do jogo, agora existem.
- **Tamanho**: junto com o do Fogo ele é o topo dos Guardiões. O corpo tem 5,8 blocos de altura, e 8,3 na terceira fase. A arena dele tem 28 blocos de raio. Todos os golpes cresceram com ele, e os avisos ficaram mais longos para dar tempo de sair a pé.
- **Memória**: ele guarda o último tipo de golpe que o feriu, e a luz do peito mostra qual é. O mesmo golpe de novo não faz nada e, a partir da quinta repetição, o cura. Ele esquece em 8 segundos ou quando outro tipo o acerta. Magia continua ferindo o dobro.
- **Passo Sombrio** (garra, 11 de dano): afunda no chão e sai atrás do alvo. Virar e bater antes da garra o atordoa por 3,5 segundos, recebendo 25% a mais.
- **Asas do Vazio** (3 ou 5 crescentes, 8 cada) e **Pérolas do Exílio** (4 ou 6, 7 cada, e jogam quem acertam para outro lugar): Refletir devolve os dois. As crescentes têm 9 blocos de largura, passam rente ao chão e podem ser puladas.
- **Buraco Negro** (4,5 segundos, alcance de 24 blocos): uma esfera negra com anel de luz, disco de pinceladas que gira mais rápido por dentro, a luz do disco dobrada por cima e por baixo, raios e tinta em volta. Puxa quem está perto, com a vida e a mana, e estoura no fim (9). Três magias que o firam o fazem desabar e o atordoam.
- **Rugido do Outro Mundo** (4, a até 18 blocos): cega, silencia e empurra. Um bloco no caminho protege; Visão Verdadeira evita a cegueira.
- **Casulo de Asas**: devolve magias e estoura no fim (7). Dissipar abre as asas e o atordoa.
- **Investida do Vazio** (1 ou 3 passadas, 15 cada): o caminho aparece antes no chão. No fim as garras ficam presas por 1,7 segundo. Matar um jogador com ela o cura em 200.
- **Mãos dos Mortos** (3 ou 5, 7 cada): prendem quem está no chão e não alcançam quem está no ar.
- **Segunda fase**, com metade da vida: **Olho do Fim**, três olhares. Quem estiver olhando quando ele se abre leva 13, perde um quarto da mana e fica cego. Virar o rosto basta; Refletir devolve o olhar e o atordoa.
- **Garras do Abismo** (segunda fase, três vezes, 18 cada): cinco rasgos paralelos de 64 blocos, com o caminho marcado antes no chão. **Queda dos Pilares** (18 pilares, 16 cada): cada um cai num círculo marcado e fica de pé por um tempo.
- **Terceira fase**, com um quarto da vida: ele cresce, abre um segundo par de asas e as Mãos dos Mortos ficam gigantes (14). **O Fim de Tudo**: sobe ao centro da arena, puxa todos e drena mana por 6 segundos, e estoura na arena inteira (40). É um buraco negro com mais de 20 blocos de largura, que se fecha sobre si mesmo e fica branco antes de estourar. Ficar atrás de um dos quatro pilares protege; cinco magias que o firam interrompem tudo e o atordoam.
- **Arena que se quebra**: rasgos, pilares, o Buraco Negro e o estouro final abrem valas e crateras de até 3 blocos por golpe, só dentro da barreira do ritual. O terreno volta sozinho alguns segundos depois da luta. Nada cai como item, e baús, máquinas, árvores e terrenos protegidos ficam como estão. Com `mobGriefing` desligado nada se quebra. Sempre sobra chão por baixo, para não abrir buraco para o vazio do End.
- **Ritual**: a receita é a mesma. O carvão e o Black Aurem se acendem, e ele sobe de uma poça de vazio, dentro da mesma barreira dos outros Guardiões. Quebrar o carvão antes do fim cancela e devolve as oferendas. Aparição de 5,8 segundos e morte de 6,7 segundos.
- Vida (490), armadura (16), limite de 7 por golpe e prêmios não mudaram. O intervalo entre dois golpes que contam é de 1,1 segundo, ou 0,8 com ele atordoado.
- Dez sons novos, feitos por `tools/guardians/ender_sounds.py`. O corpo vem de `tools/guardians/ender_guardian.py`. Valem as opções `Guardian_Screen_Effects` e `Slash_Impact_Frames`.
- Compêndio: a página conta como ele luta e a resposta para cada golpe, em português e inglês.
- Testado em jogo num cliente pequeno, em mundo de um jogador: dano de cada golpe nas duas fases, Refletir contra crescentes, pérolas e olhar, garra interrompida com espada, três magias de verdade contra o Buraco Negro, Dissipar no Casulo, Visão Verdadeira e bloco no caminho do Rugido, Mãos desviadas no ar, rosto virado para o Olho, memória, cura e esquecimento, enderman que o ataca, ritual completo e cancelado, Guardião preso na arena, gravar e reler a segunda e a terceira fase, dano dos golpes gigantes, pilar que protege do Fim de Tudo, cinco magias que o interrompem, terreno do End que volta igual depois da luta (raio de 28), crescentes puladas nas duas fases, luta com a inteligência dele ligada (quatro trechos, de 180, 120, 60 e 20 segundos, os dois últimos até a morte), prêmios, página do Compêndio, partículas mínimas e o disfarce da Caixa de Ilusões, que continua com o visual antigo. Testes novos para as regras, as poses, as asas e o modelo.
- Não testado: uma luta inteira sem interrupção (com magias fracas ela passa de 5 minutos), servidor dedicado, outro jogador na partida, Angelica/shaders, som ouvido no jogo e o pack completo. O equilíbrio com armas e magias do pack precisa de jogadores. Nome CR-47 mantido; identificar pelo SHA-256.

## CR-47 — 25/12/2026 (Raio, Explosão e Escavar sem limite de conjurações)

- O limite de 3 conjurações a cada 10 segundos, compartilhado por Raio, Explosão e Escavar, foi retirado, com a mensagem "3/3: aguarde".
- Continuam como estavam: raios e explosões seguidos do mesmo conjurador se juntam num só, um raio por bloco em cada tick, Zonas dessas magias pulsam a cada 1,5 segundo e Ondas têm no máximo 3 pulsos.
- Dano, custo de mana e exaustão não mudaram. O Compêndio foi atualizado em português e inglês.

## CR-47 — 25/12/2026 (Guardião do Fogo: calor, golpes de anime, ritual e morte)

- **Corpo**: a fornalha antiga continua, com rabo de fogo, orelhas e punhos grandes, agora em basalto, ouro e rocha derretida, com chamas desenhadas em código. Não há textura nova: ele usa ícones de blocos do próprio jogo.
- **Calor** (10 pontos): cada magia tira 1, terra e gelo 1,5, água 3, espada e vento meio. Sem calor ele apaga e vira pedra por 5,5 segundos: a armadura cai de 17 para 6 e ele recebe 50% a mais, ou o dobro com gelo. Enquanto arde, o gelo fere só um terço, como antes. Fogo continua curando, e agora também o acende de volta. A cada vez que é apagado ele volta com 2 pontos a mais, até 18.
- **Golpes**, todos vindos da luta antiga: Setas do Purgatório (7, ou 12 na segunda fase; Refletir devolve), Garras da Fornalha (três golpes e uma lâmina de fogo no chão), Sopro do Inferno (água na garganta o corta e o atordoa), Mergulho da Fênix (nada por baixo do chão; Escavar perto dele ou três golpes o tiram de lá), Marca da Forja (gasta a armadura do jogador; refletida, derrete a dele) e Chuva de Fogo (cada pedra avisa onde cai e deixa o chão queimando).
- **Segunda fase**, com metade da vida: ele morre como carvão e renasce em fogo azul, com asas. O fogo azul fere quem tem resistência a fogo. Ganha o Pequeno Sol: cinco colunas se erguem e só a sombra delas protege; magias o enfraquecem, e a água é a melhor.
- **Um dos dois Bosses mais fortes, com o Ender**: corpo 50% maior (6,3 blocos), arena de 28 blocos de raio em vez de 18, e golpes com alcance uns 50% maior. A vida subiu de 250 para 400 e as pausas entre os golpes ficaram menores.
- **Boss do fim**: três ataques gigantes. Erupção da Fornalha (oito braços de fogo até a borda, 17 de dano, 2 a 4 vezes seguidas, sempre onde o chão estava inteiro). Voo da Grande Fênix, a partir da segunda fase (cruza a arena 3 ou 4 vezes por uma faixa marcada antes, 18 de dano; água em pleno voo o derruba). Supernova, só na terceira (puxa todos por 7 segundos e explode com 36 de perto e 15 de longe; 7 pontos de magia a apagam, e a água vale 3).
- **Terceira fase, a Estrela Branca**, com 30% da vida: ele cresce, ganha uma coroa e quatro asas de fogo branco, e pedras em chamas caem o tempo todo.
- **Efeitos**: o Pequeno Sol e a Supernova têm superfície que se move, laços de fogo e coroa de raios; a Supernova ganha um disco girando em volta e corta o céu com luz antes de explodir. O sopro abre anéis de pressão.
- **A arena se quebra e volta**: os ataques grandes abrem valas e crateras só dentro da barreira do ritual, e todo o terreno retorna quando a luta acaba (peça comum `ArenaGround`, do Guardião da Terra). Sem ritual, nenhum golpe novo quebra blocos.
- **Ritual**: a mesma receita, no Nether. Os traços de ouro se acendem, e quebrar um deles antes do fim cancela e devolve a essência. A luta acontece na mesma barreira dos outros Guardiões. A lava em volta continua virando netherrack.
- **Morte**: ele se desfaz em carvão e uma fênix sobe do que sobrou.
- **Defeito antigo**: a fraqueza à água nunca valia para a magia de água dos jogadores, só para afogamento comum. Agora vale, com dano em dobro.
- A lava também o alimenta, mas quatro vezes mais devagar que uma magia de fogo.
- Armadura enquanto arde, limite de 7 por golpe antes dos multiplicadores e prêmios não mudaram. O intervalo entre dois golpes que contam é de 1,1 segundo, ou 0,8 com ele atordoado.
- 21 sons novos, feitos por `tools/guardians/fire_sounds.py`. Valem as opções `Guardian_Screen_Effects` e `Slash_Impact_Frames`.
- Compêndio: a página explica o calor, cada golpe e a resposta de magia, em português e inglês.
- Testado em jogo num cliente pequeno, em mundo de um jogador: dano de cada golpe, magia de água e de fogo de verdade, apagar e reacender, gelo na pedra, água no sopro, Escavar e três golpes no mergulho, Refletir contra a Marca e as setas, resistência a fogo nas duas fases, sombra e enfraquecimento do Pequeno Sol, ritual no Nether completo e cancelado, gravar e reler o calor e a arena, uma luta inteira com as três fases e a inteligência dele ligada, os três ataques gigantes com e sem resposta, o terreno todo de volta depois de uma luta no Nether, conquista, página do Compêndio e partículas mínimas. Testes novos para as regras e o corpo.
- Não testado: servidor dedicado, outro jogador na partida, Angelica/shaders, som ouvido no jogo e o pack completo. O equilíbrio com armas e magias do pack precisa de jogadores. Nome CR-47 mantido; identificar pelo SHA-256.

## CR-47 — 25/12/2026 (Guardião do Inverno: casca de gelo, punhos que voam, Zero Absoluto e a fase de titã)

- **O que veio do antigo**: o golem de neve e gelo com elmo, as argolas que giram embaixo dele, os braços que se soltam, o frio que enfraquece quem chega perto, a cura na neve, a imunidade ao gelo e o fogo em dobro. A vida subiu de 290 para 340, acima dos Bosses de orbe verde. Armadura (23), prêmios e sons de voz não mudaram. As lutas de teste abaixo foram com 290.
- **Casca de gelo**: o fogo a derrete (quatro magias). Sem ela, por 6,5 segundos, ele fica sem armadura, tudo fere 35% a mais, o raio fere em dobro e uma magia de gelo causa choque térmico: dano triplo e atordoamento. O fogo também impede a cura na neve por 6 segundos.
- **Punhos de Gelo** (5 de dano, mais 8 ao chegar; dois na segunda fase): o punho voa preso por uma corrente, tira 10% da mana e arrasta quem pegou. Passo Etéreo, Dissipar ou fogo soltam, Refletir devolve e uma Parede segura. Enquanto um punho está longe ele não usa os outros golpes.
- **Outros golpes**: garras (6 e 6), punhos no chão (8, com quatro estradas de gelo de 4), Garras do Zero (2 ou 4 cortes de 7; os rasteiros se pulam) e Avalanche (10; bater numa Parede o atordoa).
- **Segunda fase**, com metade da vida: nevasca e aurora sobre a luta, Chuva de Estalactites (8) e Zero Absoluto (12, mais 10 ao estilhaçar). Quem fica atrás de um dos quatro pilares, atrás de uma Parede ou em chamas não congela, e três magias de fogo quebram o golpe. Era Glacial: duas ondas de gelo do tamanho da arena (14 cada), com duas passagens verdes em cada uma; uma Parede também protege.
- **Terceira fase, Coração do Inverno**, com 30% da vida: ele cresce 52%, a casca volta inteira e os golpes vêm mais seguidos. Era Glacial passa a três ondas. Punhos do Titã: cinco punhos gigantes caem do céu (15 cada, mais quatro estradas de gelo de 5). Queda da Lua de Gelo: 26 no centro, 16 até 13 blocos e doze estradas de gelo de 6; três magias de fogo a desfazem no ar e o deixam atordoado.
- **Arena que se quebra**: na terceira fase os golpes gigantes abrem crateras e congelam o chão, só dentro da barreira. Usa a peça comum `ArenaGround`, do Guardião da Terra, que devolve o terreno no fim da luta e não solta itens. Com mobGriefing desligado nada quebra. Um golpe só não pula a fase: se a vida cai de uma vez abaixo das duas marcas, as transformações acontecem em seguida.
- **Ritual**: a receita é a mesma. A efígie se ergue, o selo de neve se abre e o Guardião surge na mesma barreira dos outros. Tirar uma incrustação do círculo cancela e devolve os blocos. A efígie só funciona com alguém a até 48 blocos.
- Flocos, lâminas, aurora e nevasca são desenhados em código. Só há duas texturas novas (33 KB) e 13 sons (340 KB), feitos por `tools/guardians/winter_guardian.py` e `winter_sounds.py`; outros 5 sons são os dos Guardiões da Terra e Arcano.
- Compêndio: a página explica a casca, cada golpe e a resposta de magia, em português e inglês.
- Testado em jogo num cliente pequeno, em mundo de um jogador: dano de cada golpe, casca com fogo, gelo, raio, magia e espada, choque térmico, Refletir, Dissipar, fogo, Parede e um salto como o do Passo Etéreo contra o punho, Parede contra a Avalanche e os cortes, pilar, chamas e fogo contra o Zero Absoluto, ritual completo com golens de neve, ritual interrompido, gravar e reler a fase e a casca, luta de 110 segundos com a inteligência dele ligada, passando pelas três fases até sobrar 7 de vida, a morte em forma de titã à parte, dano e passagens dos golpes gigantes, a lua desfeita com fogo, o terreno que se quebra e volta sem soltar itens, prêmios, página do Compêndio e o Braço do Guardião do Inverno arremessado pelo jogador. Testes novos para as regras, as poses e o modelo.
- Não testado: servidor dedicado, outro jogador na partida, Angelica/shaders, som ouvido no jogo e o pack completo. O equilíbrio com armas e magias do pack precisa de jogadores. Nome CR-47 mantido; identificar pelo SHA-256.

## CR-47 — 25/12/2026 (Guardião da Água: mais forte e mais recompensador)

- Troca a versão simplificada da seção do Guardião da Água abaixo. Os clones falsos continuam como estão lá.
- **De volta**: a Grande Onda (9 de dano, uma parede de água com uma só abertura), o Mundo Submerso (a arena toda inundada por 14 segundos, com jatos de 8), o Dragão das Profundezas (14) e as Lâminas da Maré Lunar já na primeira fase. As áreas e os tempos dos golpes voltaram aos da primeira versão.
- **Reforço**: vida de 100 (era 75), Chuva de Agulhas com 7, ou 12 na segunda fase (eram 6 e 10).
- **Gelo**: além de congelá-lo, uma magia de gelo derruba a água que ele ainda não soltou, seja agulha, onda ou dragão, e tira duas gotas. Continua sendo possível responder a tudo com magias de ponto azul. Refletir devolve as agulhas e o dragão, e uma parede faz o dragão estourar.
- **Prêmio**: de 1 a 3 orbes azuis (era sempre 1). Os outros prêmios não mudaram.
- 22 sons do Guardião da Água, com os da onda e do dragão.
- Compêndio atualizado em português e inglês.
- Testado em jogo num cliente pequeno, em mundo de um jogador: dano de cada golpe, gelo contra agulhas, onda, dragão e inundação, Refletir, clones, luta inteira do ritual aos prêmios (59 segundos) e a quantidade de orbes em 60 quedas. Não testado: servidor dedicado, outro jogador, Angelica/shaders, som ouvido no jogo e o pack completo. Nome CR-47 mantido; identificar pelo SHA-256.

## CR-47 — 25/12/2026 (Guardião da Terra: novas respostas e mais orbes, e terreno das arenas)

- **Mais fortinho**: a vida passa de 140 para 170 e o soco duplo dá 5 e 6 de dano (eram 4 e 5). Os outros golpes não mudam.
- **Prêmio**: solta de 1 a 3 Orbes do Infinito azuis (era 1).
- **Respostas com magias azuis**: Dano de Gelo congela o punho erguido na esmagada e na fissura, se ele não estiver acostumado ao gelo. Escavar agora também despedaça a rocha ainda nas mãos dele. Refletir, Parede, Passo Etéreo e voo continuam como antes.
- **Terreno das arenas**: `BossArena` ganhou `take`, `put`, `crater` e `ball`, que mudam blocos só dentro da arena. Tudo volta quando a luta acaba, quando o chefe some ou depois de fechar o mundo no meio. Blocos com conteúdo, inquebráveis, árvores, vizinhos de líquido e claims de outros não são tocados, nada disso solta itens, e a regra `mobGriefing` desligada impede tudo. O Guardião da Terra não usa; é para os chefes do fim.
- Compêndio: a página do Guardião explica as respostas novas, em português e inglês.
- Testado em jogo num cliente pequeno, em mundo de um jogador: dano de cada golpe, Gelo e Escavar em cada caso, Orbes soltos em 60 mortes, luta inteira do ritual aos prêmios com um jogador automático, e terreno devolvido com tocha, trilho, areia, tapete, porta, baú e água por perto, com o chefe removido e com o mundo reaberto no meio.
- Não testado: servidor dedicado, outro jogador na partida, claims do FTB Chunks, queda do servidor no meio da luta, Angelica/shaders, som ouvido no jogo e o pack completo. Nome CR-47 mantido; identificar pelo SHA-256.

## CR-47 — 25/12/2026 (Guardião da Natureza: Boss de fim de jogo, três fases e arena que se quebra)

- **Como o antigo**: continua o ceifador de troncos com foice e escudo, chamado pela morte de cinco dríades. Vida (500), armadura (20), fraqueza a fogo, cura com água e prêmios não mudaram.
- **Um ano em uma luta**: primavera, outono com metade da vida, inverno com um terço, e a primavera volta quando ele morre. Corpo e efeitos são desenhados por código sobre uma única textura.
- **Primavera**: Ceifa em três cortes, Foice Bumerangue (Refletir devolve, tira 24 e o derruba), Redemoinho (duas magias de gelo param), Investida da Besta (uma parede gasta o escudo) e Raízes Famintas. O escudo protege a frente e queima com fogo; quebrado, ele cai e fica sem armadura.
- **Outono**: Jardim das Dríades (cortar as três flores que o curam o derruba) e Última Colheita (duas magias de fogo ou quatro de outro tipo interrompem).
- **Inverno, a terceira fase**: Árvore do Fim do Mundo (três batidas de raízes em fatias marcadas, 16 de dano cada; quatro magias de fogo ou sete de outro tipo derrubam a árvore), Foice dos Mil Invernos (18 blocos, duas voltas, 16 cada; pule ou fique colado nele) e a Última Colheita em três faixas.
- **Arena que se quebra**: no inverno a neve cobre o chão, raízes e colheita abrem valas e a foice corta o que está em pé. Só dentro da barreira, e o terreno volta depois da luta. Com `mobGriefing` desligado nada quebra. A peça (`ArenaGround`) é comum a todos os Guardiões.
- 20 sons novos, feitos por `tools/guardians/nature_sounds.py`. Compêndio atualizado em português e inglês.
- Testado em jogo num cliente pequeno, em mundo de um jogador: dano e resposta de cada golpe, ritual, barreira, salvamento, prêmios, terreno comparado bloco a bloco antes e depois, e luta completa com um robô (77 segundos).
- Não testado: servidor dedicado, outro jogador na partida, Angelica/shaders, som ouvido no jogo e o pack completo. Nome CR-47 mantido; identificar pelo SHA-256.

## CR-47 — 25/12/2026 (Bosses de orbe verde: mais prêmio e mais vida)

- **Ar, Arcano, Vida e Relâmpago** deixam de 1 a 3 orbes verdes do infinito, em vez de sempre 1. Como antes, só quando um jogador dá o golpe final. Os outros prêmios não mudaram.
- **Pequeno reforço na vida**: Ar de 220 para 260, Arcano de 115 para 150, Vida de 200 para 240 e Relâmpago de 250 para 290. A segunda fase continua na metade.
- Dano, armadura, limite de 7 por golpe e regras de cada luta não mudaram.

## CR-47 — 25/12/2026 (Guardião da Água: Boss de início, visual de anime e ritual)

- **Lugar na progressão**: é um dos dois primeiros Bosses (orbe azul). Tem poucos golpes, áreas pequenas e mais de um segundo de aviso antes de cada um. Todas as respostas são magias de ponto azul: gelo, raio, Nado Veloz e Visão Verdadeira.
- **O que veio do antigo**: relativamente fraco e trapaceiro, agulhas de água, giro, cópias que confundem e a resistência a golpes comuns, com raio como fraqueza.
- **Corpo**: um ser de água com máscara escura, cabelo de ondas e um aro de ouro, com cinco gotas girando em volta. É azul na primeira fase e verde abissal na segunda. Corpo e efeitos são desenhados por código, sem textura nova.
- **Fluidez**: enquanto houver gotas, 60% de cada golpe atravessa a água. Uma lâmina tira um quarto de gota, uma magia tira uma e o raio tira duas e fere em dobro. Magia de água o cura. Sem gotas ele perde a forma por 3,5 segundos e recebe 25% a mais.
- **Gelo**: uma magia de gelo o deixa lento e a segunda o congela. No meio do redemoinho ou da maré cheia, uma só basta. Depois de quebrado, ele fica 13 segundos sem poder ser congelado.
- **Chuva de Agulhas** (5, ou 7 na segunda fase; 5 de dano cada): gelo antes de elas saírem derruba todas e tira duas gotas dele. Quem já tem Refletir pode devolvê-las.
- **Sob o Espelho** (9): ele vira poça, segue o alvo e sobe num jato. Lâminas não o acertam ali; o raio o arranca do chão.
- **Redemoinho** (4 por acerto e 6 no estouro): puxa quem está a até 7 blocos.
- **Três Águas**, a marca do Boss antigo: ele se esconde entre duas cópias falsas logo no começo e de novo 15 segundos depois que elas somem, nas duas fases. As cópias imitam as agulhas dele, e o aro de ouro delas gira ao contrário. Bater numa falsa solta a Fúria do Enganado; acertar o verdadeiro desfaz as cópias e o derruba. Com Visão Verdadeira as cópias não aparecem.
- **Segunda fase**, com metade da vida: Lâminas da Maré Lunar (3; 8 de dano; pule a deitada, saia da que vem em pé) e Maré Cheia (poça de 9 blocos de raio por 10 segundos, com jatos de 8 de dano).
- **Ritual**: a receita é a mesma. O selo se abre e ele surge dentro da mesma barreira dos outros Guardiões, em azul. Quebrar uma das incrustações antes do fim cancela e devolve as oferendas. Aparição de 5,4 segundos e morte de 6,6 segundos, com chuva e arco-íris.
- Vida (75), armadura (10), limite de 7 por golpe e prêmios não mudaram.
- 20 sons novos, feitos por `tools/guardians/water_sounds.py`. Valem as opções `Guardian_Screen_Effects` e `Slash_Impact_Frames`.
- Compêndio: a página explica a fluidez, cada golpe e a resposta de magia, em português e inglês.
- Testado em jogo num cliente pequeno, em mundo de um jogador: dano e área de cada golpe, espada, fogo, raio, água e gelo contra ele, gelo e Refletir contra as agulhas, raio contra a poça, cópia falsa e verdadeira, Visão Verdadeira, gelo na maré cheia, troca de fase, ritual completo e cancelado, luta inteira do ritual aos prêmios (40 segundos, com 9 de dano sofrido, só com magias de ponto azul), sair do mundo e voltar com ele na segunda fase e partículas mínimas. Testes novos para as regras e as poses.
- Não testado: servidor dedicado, outro jogador na partida, Angelica/shaders, som ouvido no jogo e o pack completo. O equilíbrio com armas e magias do pack precisa de jogadores. Nome CR-47 mantido; identificar pelo SHA-256.

## CR-47 — 25/12/2026 (Guardião do Ar: concentração, tornados e ritual)

- **Como o antigo**: continua o chefe que voa, solta redemoinhos e faz o furacão, imune a vento e fraco a raio. Vida (220), armadura (14), limite de 7 por golpe, receita, prêmios e o dano do furacão (12) não mudaram.
- **Corpo**: porcelana e ouro, cachecol de vento e oito penas de cristal nas costas, que são a concentração dele. A energia é verde-água na primeira fase e azul-tempestade na segunda.
- **Concentração**: cada golpe apaga uma pena e raio apaga três; durante o Furacão e o Olho do Furacão, uma a mais. Magias que não são raio ferem metade. Sem penas, ele cai atordoado por 3,7 segundos, a magia fere com força total e ele recebe 25% a mais. Depois as penas voltam.
- **Redemoinhos** (2, ou 3 na segunda fase; 4 de dano): perseguem, levantam e às vezes arrancam uma peça da armadura. Repelir devolve cada um, e cada um tira 4 de vida e 2 penas.
- **Lâminas de Vento** (3, ou 5; 8 de dano): cortes em pé e deitados que voam em linha.
- **Passo do Vento** (1, ou 3; 9 de dano): a linha aparece no chão antes de ele atravessar.
- **Furacão**: puxa para perto e explode com 12 de dano, jogando para o alto. O aviso vermelho mostra onde ele alcança.
- **Segunda fase**, com metade da vida: Queda do Falcão (ele some no céu, a marca segue o alvo e trava, 12 de dano) e Olho do Furacão (tempestade na arena inteira, 3 de dano a cada meio segundo fora do olho; Atrair o derruba).
- Poço gravitacional impede que o vento levante o jogador.
- **Queda da plataforma**: com a arena aberta, uma corrente de ar traz de volta quem cair, por 6 de dano. Antes a queda era morte certa.
- **Ritual**: a receita é a mesma. A barreira é a dos outros Guardiões, em verde-água, e o anel de ouro fica no lugar. Aparição e morte novas.
- 15 sons novos, feitos por `tools/guardians/air_sounds.py`. Ele era mudo: os três sons que o código antigo pedia nunca existiram no JAR. Corpo e texturas vêm de `tools/guardians/air_guardian.py`. Quase todo o efeito é desenhado por código. Valem as opções `Guardian_Screen_Effects` e `Slash_Impact_Frames`.
- Compêndio: a página explica a concentração, cada golpe e a resposta de magia, em português e inglês.
- Testado em jogo num cliente pequeno, em mundo de um jogador: dano de cada golpe, cada tipo de dano contra a concentração, Repelir, Atrair, atordoamento, segunda fase, gravar e reler, ritual completo, queda da plataforma e 75 segundos de luta com a inteligência dele ligada.
- Não testado: servidor dedicado, outro jogador na partida, Angelica/shaders, som ouvido no jogo e o pack completo. Nome CR-47 mantido; identificar pelo SHA-256.

## CR-47 — 25/12/2026 (Guardião do Relâmpago: tambores de trovão, visual de anime e ritual)

- **Corpo**: um senhor da tempestade sem pernas, feito de relâmpago e preso em bronze, com os mesmos braceletes grandes do antigo e seis tambores de trovão girando às costas. É azul na primeira fase e dourado na segunda. As duas texturas antigas (uns 250 KB) saíram; as novas somam 17 KB, e os efeitos são desenhados por código, com o raio novo do Lightning Strike.
- **Tambores**: guardam 12 marcas. Cheios, seguram metade de cada golpe e dão mais lanças a ele. Gelo, Água, Terra e Ender apagam 3 marcas; outras magias, 2; armas, 1. Sem marcas ele entra em curto por 4,2 segundos: a armadura deixa de contar, ele recebe 25% a mais e aceita golpes mais seguidos. Depois o céu o reacende.
- **Defeito antigo corrigido**: magia de Raio devia curá-lo, mas a regra comparava um nome de dano que não existe e nunca valeu. Agora cura e acende os tambores.
- **Lanças de trovão** (2 a 5; 7 de dano): um anel avisa onde cada uma cai. Param em blocos, voltam com Refletir e derrubam quem voa ou está montado, como as antigas.
- **Descarga Estática** (3 descargas de 8, raio de 8 blocos): a mesma nuvem e o mesmo ritmo do antigo. Água ou Gelo nesse tempo o põe em curto.
- **Para-raios**, abaixo de 75% da vida: ergue o alvo, queima, joga no chão e chama um raio, como antes. Agora há saída: sumir da vista dele, Passo Etéreo, Dissipar, duas magias certeiras ou uma oposta.
- **Runas do Trovão** (3 ou 5; 10 de dano), que Dissipar apaga; **Pulso Sináptico** (3 de dano e controles embaralhados por 10 segundos), que se pula ou se barra com Refletir; **Passo Relâmpago** (8 de dano, 1 ou 4 vezes), a investida que o código antigo deixou pela metade.
- **Segunda fase**, com metade da vida: Trovão Dourado, golpes mais seguidos e **Juízo do Trovão**: raios (6) por 5 segundos e uma lança do céu (18) em 20 blocos. Quatro para-raios servem de abrigo. Apagar os tambores a desfaz.
- **Ritual**: a receita é a mesma e continua pedindo tempestade e três raios. Depois deles o selo se abre e o Guardião surge dentro da barreira dos outros. Quebrar o anel no meio cancela e devolve as grades e a bateria. Bateria com mana continua caindo no chão, como antes.
- Vida (250), armadura (18), limite de 7 por golpe e prêmios não mudaram.
- 15 sons novos, feitos por `tools/guardians/lightning_sounds.py`. Corpo e texturas vêm de `tools/guardians/lightning_guardian.py`. Valem as opções `Guardian_Screen_Effects` e `Slash_Impact_Frames`.
- O verificador `VerifyAnimationInheritanceJar` pedia a classe antiga do para-raios, que saiu; agora ele confere todas as inteligências do mod, não só as da AnimationAPI.
- Compêndio: página nova em português e inglês. As outras línguas continuam com o texto antigo.
- Testado em jogo num cliente pequeno, em mundo de um jogador: dano de cada golpe; Refletir e parede contra as lanças; Gelo e Fogo na Descarga; Dissipar, Passo Etéreo, magias e parede contra o Para-raios; Dissipar nas runas; pulo e Refletir no Pulso; abrigo e quebra do Juízo; Raio curando; troca de fase; gravar e reler; ritual inteiro, interrompido e com bateria carregada; luta inteira com a inteligência dele ligada (97 segundos); prêmio e a página do Compêndio. Testes novos para as regras, as poses e o modelo.
- Não testado: servidor dedicado, outro jogador na partida, Angelica/shaders, partículas mínimas, som ouvido no jogo e o pack completo. Nome CR-47 mantido; identificar pelo SHA-256.

## CR-47 — 25/12/2026 (Guardião da Vida: filhos, fios e visual de anime)

- **Corpo**: a mesma semente dourada na mão de mármore, com os quatro selos verdes girando em volta. Agora ela se abre em pétalas, tem um olho dentro e asas de luz: duas na primeira fase, seis na segunda. Usa a textura antiga; asas, halo, olho e selos são desenhados pelo código.
- **Filhos da Vida**: como antes, ele quase nunca luta sozinho. Chama 3 criaturas (4 menores na segunda fase) e as prende com fios de luz. Enquanto houver fio, cada golpe nele corre até um filho. **Corrigido**: antes o golpe chegava aos aliados com dano zero, então protegê-lo não custava nada a eles.
- Dissipar corta os fios por 8 segundos. Sem nenhum filho vivo, ele fica atordoado por 4,5 segundos e recebe 25% a mais.
- **Almas**: a vida de um filho caído volta para ele e o cura em 6. Quem tocar nela no caminho fica com a cura (4).
- **Sementes da Vertigem** (4 ou 7; 6 de dano): dão náusea e embaralham os movimentos, como o antigo projétil dele. Refletir devolve a semente e ela tira 8, mesmo com os fios.
- **Batimento** (4 ou 6 ondas; 8 de dano): pule cada onda. **Abraço das Asas** (7 de dano): arremessa quem está a menos de 6 blocos.
- **Renascer**: ele se cura em 3 por vez, até 33, com o coração exposto e sem fios. Golpes o interrompem e o atordoam; fogo, gelo, terra, arcano e trevas valem o dobro.
- **Segunda fase**, com metade da vida: Fio do Destino (3 de dano por vez, que ele recebe como cura; quebra a mais de 15 blocos, com uma parede no meio, com três golpes ou com Dissipar) e Penas do Serafim (seis levas de penas do céu, 10 de dano, cada uma marcada antes no chão).
- Magia sagrada o cura em 3.
- **Invocação**: a regra é a mesma, e nada foi acrescentado ao ato em si. A cena começa quando o Guardião aparece: um feixe de lua, os quatro selos e a semente que desce e se abre, dentro da mesma barreira dos outros Guardiões. Ele agora surge no centro do bloco do meio. Aparição de 6,2 segundos e morte de 8,5 segundos.
- Vida (200), armadura, limite de 7 por golpe, cura passiva e prêmios não mudaram. O intervalo entre dois golpes que contam é de 1,1 segundo, ou 0,8 com ele atordoado.
- 18 sons novos, feitos por `tools/guardians/life_sounds.py`; o corpo vem de `tools/guardians/life_guardian.py`. Nenhuma textura nova.
- Compêndio: a página mantém o texto da invocação e explica cada golpe e a resposta, em português e inglês.
- Testado em jogo num cliente pequeno, em mundo de um jogador: dano de cada golpe, fios com magia e espada, Dissipar, Refletir, alma apanhada e perdida, cura completa e interrompida, as quatro formas de quebrar o fio vermelho, as condições de noite e lua cheia da invocação, círculo de giz e velas intactos, gravar e reler a fase, luta com a inteligência dele ligada nas duas fases, prêmios, página do Compêndio e avisos com partículas mínimas. Testes novos para as regras, as poses e o modelo.
- Não testado: servidor dedicado, outro jogador na partida, Angelica/shaders, som ouvido no jogo e o pack completo. O equilíbrio com armas e magias do pack precisa de jogadores. Nome CR-47 mantido; identificar pelo SHA-256.

## CR-47 — 25/12/2026 (Raio: visual novo para cada forma da magia)

- **O raio é desenhado por código**, sem nenhuma imagem: tronco quebrado com galhos, uma guia fraca que desce, a descarga forte e dois repiques. No chão ficam veios que esfriam do branco para o laranja.
- **Cada forma tem o seu raio**: o Projétil é o próprio raio voando; o Feixe é um arco contínuo que sai da mão; a Área chama vários raios do céu; a Zona carrega o chão e descarrega; a Onda é uma cortina de raios que avança; a Parede é uma rede elétrica; a Corrente pula de alvo em alvo; o Toque vai da mão ao alvo; a Runa sobe do chão; em si mesmo cai um raio do céu. Debaixo de teto, o raio sai do teto.
- O modificador Cor muda a cor do raio. Quanto mais raios juntos, mais grosso e mais alto o trovão.
- Dano, custo, alcance e limites da magia não mudaram.
- Peso: o que é pequeno demais para se ver de longe não é desenhado, e há um teto por quadro. A opção de gráficos baixos corta galhos e raios; sem gráficos, fica só o trovão. `Slash_Impact_Frames=false` tira o clarão do céu.
- **Servidor e clientes precisam do mesmo JAR**: o pacote do impacto agora leva a forma e os pontos atingidos.
- `BoltClient` tem chamadas prontas para outros efeitos usarem o mesmo raio.
- Testado em jogo num cliente pequeno, em mundo de um jogador: as dez formas, o feixe também em primeira pessoa, o modificador Cor e um raio debaixo de teto.
- Não testado: servidor dedicado, outro jogador na partida, Angelica/shaders, som ouvido no jogo, gráficos baixos e o pack completo.
- **Corrigido**: segurar um Feixe com Raio, Explosão ou Escavar não acertava ninguém, porque cada instante contava como uma conjuração e o limite de 3 em 10 segundos fechava antes do primeiro acerto. Agora segurar conta como uma só e o Feixe acerta a cada meio segundo; soltar e apertar de novo conta outra. Nome CR-47 mantido.

## CR-47 — 25/12/2026 (JAR menor, sem mudar o visual)

- O JAR caiu de 55,6 para uns 40,8 MB. As imagens foram recomprimidas sem perda, inclusive as de dentro dos modelos `.bbmodel`. As 1.620 imagens que ficaram foram lidas pelo Java antes e depois, e saíram iguais pixel por pixel.
- **Ícones de magia**: 137 dos 803 eram cópias e agora usam a mesma imagem. A ordem está em `assets/arsmagica2/spell_icons.txt` e é a mesma de antes, porque cada magia guarda só a posição do ícone. Ícone novo entra no fim da lista; um teste confere isso.
- **Saíram 9 imagens que nunca apareciam**: `anime_storm_cloud_cr34`, `lightning_bolt`, `lightning_dragon`, `red`, `seerStoneGui_old`, `magicFont`, `mageLight`, `magic_wall` e a prévia `chromaticraft_burrow`, que o código já escondia. O clarão vermelho da tela, que nada ligava, saiu junto.
- Três círculos de conjuração (Blizzard, Raio lunar e Starfall) tinham a mesma geometria de outros e agora compartilham o arquivo. Cada um continua com as próprias cores.
- `tools/optimize_images.py` recomprime imagens novas sem mudar as cores.
- Testado num cliente pequeno, comparando com o JAR anterior: os 803 ícones de magia iguais e na mesma posição, a tela de personalizar magia, a árvore de habilidades, os 16 círculos e os 11 raios carregados. Não testado: servidor dedicado, Angelica e o pack completo.

## CR-47 — 25/12/2026 (Guardião Arcano: duelo de contramagia, visual de anime e ritual)

- **Corpo**: um manto vazio com capuz, cajado e livro aberto, com três cartas girando em volta. A energia é violeta na primeira fase e magenta na segunda, e as cartas mostram a afinidade da proteção.
- **Proteção elemental**: tem 6 pontos. A afinidade oposta tira 2 e fere com força total; as outras tiram 1 e ferem metade; a mesma afinidade o cura em 3. Lâminas passam 35% e ele empurra quem chega perto. Sem pontos, ela se parte e ele fica atordoado por 3,5 segundos, recebendo 25% a mais. Onze segundos depois ele veste a afinidade que mais o feriu, menos a que acabou de se partir.
- **Lanças de Akasha** (5, ou 8 na segunda fase; 6 de dano): saem de selos atrás dele e param em blocos. Refletir devolve todas as de uma leva, e cada uma tira 4 de vida e 1 ponto da proteção.
- **Corte de Selos** (3 ou 5 linhas; 10 de dano): cada linha aparece no chão quase 1 segundo antes de cortar.
- **Contramágica**: por 2 segundos, quem conjurar a até 26 blocos perde a magia, leva 6 de dano e fica em silêncio por 3 segundos. Um golpe de arma nesse tempo o atordoa.
- **Véu**: se alguém chega perto, ele some, reaparece longe e deixa um selo que explode (7 de dano).
- **Segunda fase**, com metade da vida: Três Reflexos (dois são falsos; bater num falso devolve 5 de dano, acertar o verdadeiro desfaz os outros e o atordoa; com Visão Verdadeira os falsos não aparecem), Expansão de Domínio (14 segundos numa biblioteca de 18 blocos de raio, com colunas de luz de 8 de dano; Dissipar ou quebrar a proteção a desfaz) e Juízo Arcano (raio que segue o alvo devagar, 5 por acerto; três magias certeiras ou Refletir o quebram).
- **Ritual**: a receita é a mesma. O atril e as estantes se acendem, o selo se abre e o Guardião surge dentro da mesma barreira do Guardião da Terra, em violeta. O livro do atril e os blocos ficam no lugar. Aparição de 5,6 segundos e morte de 6,4 segundos.
- Vida (115), armadura, limite de 7 por golpe e prêmios não mudaram. O intervalo entre dois golpes que contam é de 1,1 segundo, ou 0,8 com ele atordoado.
- 19 sons novos, feitos por `tools/guardians/arcane_sounds.py`. Corpo e texturas vêm de `tools/guardians/arcane_guardian.py`. Valem as opções `Guardian_Screen_Effects` e `Slash_Impact_Frames`.
- Compêndio: a página explica a proteção, cada golpe e a resposta de magia, em português e inglês.
- Testado em jogo num cliente pequeno, em mundo de um jogador: dano de cada golpe, Contramágica com magia de verdade e com espada, proteção com a afinidade oposta, neutra e igual, Refletir contra as lanças e o raio, três magias contra o raio, reflexo falso e verdadeiro, Visão Verdadeira, Dissipar no Domínio, borda do Domínio, ritual completo com os blocos do altar intactos, gravar e reler a fase e a proteção, luta inteira com a inteligência dele ligada, prêmios, página do Compêndio, partículas mínimas e o disfarce da Caixa de Ilusões, que continua com o visual antigo. Testes novos para as regras, as poses e o modelo.
- Não testado: servidor dedicado, outro jogador na partida, Angelica/shaders, som ouvido no jogo e o pack completo. O equilíbrio com armas e magias do pack precisa de jogadores. Nome CR-47 mantido; identificar pelo SHA-256.

## CR-47 — 25/12/2026 (Guardião da Terra: combate de magia, ritual e morte)

- **Armadura de pedra**: seis placas cobrem o Guardião. A espada quebra um quarto de placa por golpe, a magia uma, terra uma e meia, gelo duas e raio meia. Sem placas, o núcleo fica exposto por 6 segundos e ele recebe o dano inteiro, sem armadura; com placas, só metade. Depois as placas voltam. Na segunda fase elas racham um quarto mais devagar.
- **Cada golpe tem uma resposta mágica**, que quebra duas placas e o deixa atordoado: Refletir devolve a rocha arremessada, uma Parede segura a fissura e a onda no chão, Passo Etéreo ou voo escapam do salto no último instante, e Escavar mirado na rocha gigante a despedaça. Quem não tem essas magias ainda pode desviar de tudo, como antes.
- **Ele aprende**: repetir o mesmo elemento baixa a força da magia para 70% e depois 35%, e o núcleo fica da cor desse elemento. Ele esquece com o tempo, ou quando outro elemento o acerta.
- **Ritual**: a receita é a mesma. As três oferendas flutuam, as tochas se acendem uma a uma, o selo se abre e o Guardião surge. Quebrar uma tocha antes do fim cancela e devolve as oferendas; fechar o servidor no meio também devolve. O ritual não destrói mais o terreno.
- **Arena**: uma barreira de 18 blocos de raio cerca a luta, segura o Guardião e empurra de volta quem tenta sair. Golpes de fora não o ferem, e ele não quebra blocos ali dentro. Some no fim, ou depois de 30 segundos sem ninguém vivo dentro.
- **Morte**: a armadura que resta cai, o chão se ergue em volta dele, a luz do último elemento que o feriu escapa pelas rachaduras e, no estouro, as três oferendas sobem e viram estrelas.
- **Defeito antigo**: em mundo de um jogador, os itens jogados nos rituais eram vigiados pela parte do cliente. Agora é a do servidor, como no servidor dedicado. Vale para todos os rituais que usam itens.
- Compêndio: a página explica a armadura, as respostas, o aprendizado e a arena, em português e inglês.
- Base comum para outros chefes em `am2/bosses/magic` (elementos, memória, arena e ritual).
- Testado em jogo num cliente pequeno, em mundo de um jogador: ritual completo e cancelado, cada resposta mágica com e sem a magia (contra o salto, Passo Etéreo e voo), golpe de fora ignorado, Guardião preso na arena, salvar e reler a armadura e a arena, luta só com fogo, e uma luta inteira do ritual aos prêmios com os blocos intactos. Testes novos para as regras da armadura.
- Não testado: servidor dedicado, outro jogador na partida, Angelica/shaders, som ouvido no jogo e o pack completo. O equilíbrio com armas e magias do pack precisa de jogadores. Nome CR-47 mantido; identificar pelo SHA-256.

## CR-47 — 24/12/2026 (Guardião da Terra: visual de anime e luta nova)

- **Corpo**: golem de pedra novo, com contorno de tinta, moldura de ouro, núcleo de luz e cristais. Braços e mãos articulados, com poses próprias em cada golpe. A energia é verde na primeira fase e cor de brasa na segunda.
- **Aparição** (5 segundos, intocável): um selo se abre no chão, as pedras saem da terra e se encaixam uma a uma, os olhos acendem e o rugido empurra quem está perto. O nome dele aparece na tela.
- **Golpes**: soco duplo (4 e 5 de dano), esmagada (8), arremesso de rocha (10, ou 5 ao lado), Punho Meteoro (salto, 12) e fissura de espinhos (9). A área do salto e o caminho da fissura aparecem em vermelho antes. Esmagada e salto soltam uma onda no chão (4 a 5), que se evita pulando.
- **Segunda fase**, com metade da vida: o núcleo se rompe, ele cresce um pouco, fica mais rápido, abre três fissuras e ganha a Chuva de Monólitos (9 pedras, 8 cada) e o Juízo da Montanha (18 no centro, 9 na borda). Quatro acertos enquanto ele junta a rocha a quebram e o deixam atordoado por 3 segundos.
- **Morte** (5,6 segundos): cai de joelhos, as pedras flutuam, a luz escapa e tudo estoura em ouro. Os prêmios caem no fim. A cena de vitória espera essa animação, e o Cortar não deixa metades dele.
- **Defeitos do Guardião antigo**: a mira do soco confundia graus com radianos e acertava para o lado errado, e só um dos braços se mexia. Os dois foram substituídos.
- Vida (140), armadura, limite de 7 por golpe, prêmios e ritual não mudaram. O corpo que recebe golpes ficou maior: 2,4 por 4,4 blocos (era 1,5 por 3,5).
- Oito sons novos, sintetizados por `tools/guardians/earth_sounds.py`. Corpo e texturas vêm de `tools/guardians/earth_guardian.py`.
- Nova opção de cliente `Guardian_Screen_Effects` (ligada): desligue se for sensível a luz piscando. Desligar `Slash_Impact_Frames` também tira os clarões daqui. Com partículas "Mínimas" ficam só o corpo, os golpes e os avisos de perigo.
- Compêndio: a página do Guardião explica os golpes e como escapar, em português e inglês. O texto dizia que ele destrói uma grande área ao surgir, o que o código nunca fez; foi tirado. Na página, o corpo agora cabe na moldura.
- Há um pacote novo: servidor e jogadores precisam do mesmo JAR, como sempre.
- Testado em jogo num cliente pequeno (AM2.5 e bibliotecas), em mundo de um jogador: dano e alcance de cada golpe, onda evitada no ar, luta completa até a morte, prêmios, rocha quebrada, salvar e recarregar na segunda fase, sair do mundo no meio de um golpe, partículas reduzidas e mínimas, opção desligada e página do Compêndio. Testes novos para tempos, escolha dos golpes, poses e modelo.
- Não testado: invocação pelo ritual, servidor dedicado, outro jogador na partida, Angelica/shaders, som ouvido no jogo e o pack completo. O equilíbrio do dano com armaduras do pack precisa de jogadores. Nome CR-47 mantido; identificar pelo SHA-256.

## CR-47 — 24/12/2026 (Cortar e Fim do Mundo: visual de anime e quatro defeitos)

- **Visual**: o traço corre pela linha com ponta de estrela; no impacto há um quadro negativo muito curto, a tela se parte ao longo do corte e volta, linhas de velocidade, zoom e barras de cinema (o Cortar usa uma versão mais discreta). A fenda ferve, solta raios negros, corta também o céu e se fecha das pontas para o meio com um brilho. As metades de criaturas e blocos esperam um instante, escorregam pelo corte e mostram a face cortada em brasa, com faíscas, sangue e estilhaços. A tela de desenho ganhou pincelada, vinheta na cor do feitiço e arcos de alvo. Tudo segue a cor do feitiço.
- Nova opção de cliente `Slash_Impact_Frames` (ligada): desligue se for sensível a luz piscando. Só os efeitos de tela cheia saem.
- **Alvos poupados**: o corte feria animais domados, matava as próprias invocações e feria criaturas em claim de outra pessoa. Agora poupa os três e os colegas de time, e publica o `AttackEntityEvent`, que é por onde o FTB Chunks protege criaturas. Animais e aldeões sem dono continuam sendo cortados.
- **Altura do mundo**: blocos abaixo de Y 1 e acima de Y 255 não eram cortados com o Akashic Bellow. Agora vale a altura real do mundo.
- **Limpeza**: tela aberta, desenho pendente e espera ficavam guardados ao sair, trocar de dimensão, renascer ou fechar o mundo. Agora são limpos (a espera só ao sair).
- **Queda do jogo**: perder a conexão com a tela de desenho aberta derrubava o cliente. Corrigido.
- **Custo do Fim do Mundo**: o traço mais longo gasta 32000 de mana (antes 142) e o mais curto 16000 (antes 40), além dos 120 do componente. Só é cobrado ao cortar; sem o mínimo, a tela não abre e o chat avisa. Ajustável em `World_Slash_Mana_Cost`. O Cortar (Prata) não mudou.
- Dano, alcance e sons não mudaram.
- Testado em jogo num cliente pequeno (AM2.5, FTB Chunks, Akashic Bellow e bibliotecas), em mundo de um jogador: os defeitos foram reproduzidos no JAR anterior e conferidos de novo no corrigido. Testes novos para a geometria do corte.
- Não testado: servidor dedicado, outro jogador na partida, Angelica/shaders, som e o pack completo. Nome CR-47 mantido; identificar pelo SHA-256.

## CR-47 — 24/12/2026 (mesa de inscrição, altar e primeiro Compêndio)

- **Mesa de inscrição, receita perdida**: tirar o livro com Shift+clique devolvia um livro sem a receita, porque só o clique normal finalizava. Agora os dois finalizam. Com o inventário cheio, o livro fica na mesa com a receita intacta.
- **Mesa de inscrição, feitiço grátis**: o servidor confia no botão "criar feitiço" só de quem está no criativo e com receita válida. Antes, um cliente alterado criava feitiços na sobrevivência, e uma receita vazia causava erro no servidor.
- **Altar de criação**: um altar salvo no meio da criação (sair do mundo, reiniciar, chunk descarregado) voltava com outras partes, porque a leitura usava a posição na lista no lugar do id da parte. O que estava gravado era o correto; um altar que já tinha sido recarregado e salvo de novo com as partes trocadas continua errado.
- **Primeiro Compêndio em mundo de um jogador e LAN**: o livro na moldura ao lado do Etherium líquido nunca virava Compêndio desde o CR-19, porque a parte do servidor só rodava em servidor dedicado. O tick do servidor integrado agora a executa, e também o do Cortar/Fim do Mundo, que tinha a mesma falta. O servidor dedicado não muda.
- `VerifyItemFrameWatcherJar` passa a exigir que o tick do servidor integrado chame a metade de servidor das molduras.
- Testado em jogo, em mundo de um jogador, com um JAR compilado localmente (cliente pequeno, só o AM2.5 e suas bibliotecas): livro na moldura, Shift+clique com inventário livre e cheio, botão na sobrevivência e no criativo, e altar salvo em 12 de 17 itens, recarregado e concluído com as partes certas. O Shift+clique foi repetido com o Playground 0.12.1 CR4 carregado. No corte, só foi visto que o desenho passa a ser processado até o fim; acerto e dano não foram conferidos.
- CI: o Java 8 e o 17 passam a vir do Azul Zulu, porque o Adoptium está fora do ar desde 24/12 e o CI parava antes de compilar. As versões do Java, a compilação e os nomes dos arquivos não mudam.
- Compilação (`gradlew build`), testes automáticos, verificadores do JAR e verificador do Compêndio passaram no CI em 24/12/2026 (commit `14057f3`).
- Não testado: servidor dedicado, LAN com outro jogador e o pack completo. Nome CR-47 mantido; identificar pelo SHA-256.

## CR-47 — 24/12/2026 (Passagem Arcana: visual de anime)

- **Abrir**: um selo de runas gira sob o conjurador com coluna de luz e onda de choque; na tela dele, um anel de cores invertidas corre do centro para as bordas, com linhas de velocidade e zoom.
- **Parede**: os blocos saltam para os lados um depois do outro, com arestas acesas, e ficam flutuando em volta do caminho. O buraco ganha contorno de luz que treme como desenho à mão, soltando fragmentos, e as paredes de dentro mostram linhas arcanas com ondas de luz. Ao voltar ao lugar, cada bloco brilha e apaga.
- **Atravessar**: anéis, faíscas e som a cada superfície; na tela, a imagem estica com linhas de velocidade. Dentro da parede, a borda da visão brilha e as runas do selo giram nela. A pé, o conjurador deixa imagens de luz para trás (vistas em terceira pessoa e pelos outros) e um selo pequeno segue os pés.
- **Fechar**: o selo gira ao contrário e some num clarão. Em voo, tudo segue a cor da asa. Os sons são os do Portal de Recall, em outro tom.
- Nova opção de cliente `Passage_Screen_Effects` (ligada): desligue se for sensível a luz piscando. Fica só o brilho suave nas bordas. Desligar `Slash_Impact_Frames` (do Cortar) também tira os clarões daqui. Partículas em "Reduzidas" simplificam os efeitos; em "Mínimas", só os blocos se mexem.
- **Paredes presas abertas**: se o conjurador se afastasse mais de 96 blocos ou mudasse de dimensão, quem ficou por perto podia continuar vendo a parede aberta. Agora o aviso de fim vai para onde a magia estava, e o cliente fecha sozinho depois de 6 segundos sem notícia do servidor.
- **Altura do mundo**: com o Akashic Bellow, blocos acima de Y 255 não se abriam. Agora vale a altura real do mundo.
- Custo de mana, alcance, duração e proteções não mudaram. O pacote da travessia mudou: servidor e jogadores precisam do mesmo JAR, como sempre.
- Testado em jogo num cliente pequeno (AM2.5 e bibliotecas), em mundo de um jogador: a pé, em voo, desligar dentro da parede, fim da mana, troca de dimensão, partículas reduzidas e mínimas, opção desligada e conjurador que some (simulado). Testes novos para a geometria do contorno.
- Não testado: servidor dedicado, outro jogador na partida, Angelica/shaders, Futura3D, som e o pack completo. Nome CR-47 mantido; identificar pelo SHA-256.

## CR-47 — 15/12/2026 (Mão Arcana em feitiços e cajado, Mão do Colosso, Cortar e Fim do Mundo, Passagem Arcana, Escudo de Mana)

- **Mão Arcana** vira magia Prata própria (Telecinese volta a ser só uma parte de Utilidade). Funciona por feitiço (Toque, Projétil, Raio, Onda, Muralha, Zona/Runa, Corrente, Contingência de Queda) e a partir de um cajado; Raio (AoE) segura um punhado e solta; Zona vira prisão com anel de mãos; até 24 alvos chegam ao cliente. Clique de arremesso e roda funcionam em seguras com tempo. Jogador seguro só é solto pulando 8 vezes. Desenhar a aura nunca derruba o jogo e jogadores com modelo trocado (Futura3D) não são desenhados duas vezes. Arremessos em grupo não se acertam entre si e blocos só quebram no clique de arremesso. O modificador Raio leva vizinhos (criaturas e blocos); AoE não é aceito e a mesa de inscrição recusa.
- **Mão do Colosso** (magia Dourada acima da Mão Arcana): tecla de desmembrar (botão do meio) rasga as criaturas seguidas em pedaços de modelo que todos veem; mensagem de morte para jogadores.
- **Cortar (Prata) e Fim do Mundo (Dourada)**: um corte desenhado na tela corta criaturas e blocos ao longo da linha. Dois tempos (traço, pausa, o mundo se desfaz), anéis de alvo, som de lâmina ao desenhar, sangramento, criaturas e blocos partidos, cor por elemento/Solar/Lunar/Cor, rachaduras no céu, sons e texturas próprios. Solar e Lunar reforçam alcance, raio, duração e dano; traços têm tamanho máximo e terminam sozinhos se rabiscados. Registra cada etapa do corte no log e avisa quando o desenho foi curto demais. Novas telas, pacotes, desbloqueios e entradas no Compêndio.
- **Passagem Arcana** (magia Dourada): liga e desliga atravessar paredes, com custo de mana contínuo, e funciona também nas camadas abaixo de zero (AkashicBellow). Em voo, a travessia vira uma bolha sem chão e visível ao redor de quem atravessa; Speed acelera o voo. Protótipo `/am2atravessar` da sequência de testes.
- **Escudo de Mana** como estado alternável que bloqueia golpes com painéis hexagonais, bolha de fase estilo anime, envolve o corpo em fogo, lava e explosões e segura as chamas; cobra o golpe depois do Escudo Mágico e da Resistência.
- **Visão Verdadeira** revela jogadores invisíveis (também com mods de modelo), desenha as runas de todos pelo atlas de itens e o que revela brilha em branco no próprio formato.
- **Arsenal dos Reis**: as espadas aterrissadas atingem com fogo, gelo ou raio e as cravadas viram pó dourado; a espada de diamante ataca com gelo; correntes douradas seguram quem a chuva atinge até a espada gigante cair; olhar um chefe vira toda a chuva sobre ele; a espera é de 30 segundos, com ou sem a Espada do Infinito; armas do Tinkers' Construct e do Draconic Evolution contam o ataque real.
- **Etherium**: o altar desenha dez vezes mais rápido e mostra o fluxo, o pó purificado alimenta o Obelisco, Prisma Celestial mais rápido; a Bateria de Mana transfere dez vezes mais rápido, com raio na cor do Etherium.
- Correção: o tick do cliente dos Meteoros não falha mais quando o servidor integrado não existe.
- Compilação (`gradlew build`), testes automáticos e verificador do Compêndio (PASS) em 15/12/2026; não testado em jogo nesta revisão. Nome CR-47 mantido; identificar pelo SHA-256.

## CR-47 — 04/12/2026 (ritual de World Fusion sem minigames)

- Os três minigames (velas, raios e pulso) saíram do ritual de World Fusion por causa de problemas: a cena corre direto e, ao terminar, funde o jogador e entrega a recompensa. Requisitos, reagentes e recompensa não mudaram.
- Só há falha se o conjurador morrer ou sair do jogo durante a cena. Afastar-se do altar não conta mais.
- O código dos minigames continua no mod, desligado, para uma revisão futura.
- Compilação e testes automáticos; não testado em jogo. Nome CR-47 mantido; identificar pelo SHA-256.

## CR-47 — 03/12/2026 (Tornado respeita claims do FTB Chunks)

- O Tornado de jogador não puxa, não fere e não persegue mobs e jogadores dentro de um claim onde quem lançou não pode editar blocos (o dano de destroços arremessados também é barrado). Blocos já eram protegidos. O FTB Chunks é opcional.
- Testado numa cópia do Forbidden Series 6.8 (um jogador): em claim alheio, animal, monstro e blocos intactos; fora e no próprio claim, o Tornado age. Não testado: outro jogador como alvo, destroços e servidor dedicado. Itens soltos nunca foram alvo do Tornado. Nome CR-47 mantido; identificar pelo SHA-256.

## CR-47 — 03/12/2026 (versão)

- Reúne como CR-47 o trabalho registrado abaixo desde o plano de evolução: Voo com asas, Portal de Recall, Mão Arcana, Arsenal dos Reis, Oculus novo e correções.

## CR-46 — 03/12/2026 (Aura do Outro Mundo: poções e fogos pela rede ME)

- O ritual não achava no terminal ME as poções (dano diferente de 0) nem foguetes e estrelas com NBT: a busca aproximada do AE2 só cobre a faixa de dano de itens que se desgastam. Agora a lista da rede é percorrida; foguetes e estrelas valem com qualquer NBT, como no altar. Os demais itens com NBT (nomeados, encantados) continuam poupados.
- Com pouca energia a rede não entrega mais só parte do pedido, e o que ela recusar de volta cai no terminal em vez de sumir.
- Conferido por testes automáticos; não testado em jogo. Nome CR-46 mantido; identificar pelo SHA-256.

## CR-46 — 03/12/2026 (câmera do encolhido não entra no chão)

- Com o Futura3D, a visão do modelo baixava a câmera e o AM2 baixava de novo: encolhido, a câmera ficava 0,63 bloco abaixo dos pés (0,83 agachado). Enquanto o jogador local está encolhido, o AM2 fica com a câmera (0,42; agachado 0,34).
- O ajuste de câmera do encolhimento e da inversão estava preso ao balanço da câmera (método ofuscado errado, `blt.g` em vez de `blt.h`): com View Bobbing desligado não rodava. Corrigido.

## CR-46 — 03/12/2026 (raio do mod não vira bruxa)

- Raios criados pelo Ars Magica (Storm, afinidade Raio, chefe e rituais) não atingem mais aldeões: com o Et Futurum, aldeão atingido por raio vira bruxa, e vários raios juntos criavam uma bruxa por raio (5 raios, 5 bruxas no teste), travando o servidor. O raio natural segue igual.

## CR-46 — 01/12/2026 (Arsenal dos Reis, etapa 5: rede ME do Applied Energistics 2)

- Com o AE2 instalado, agachar e clicar com a magia num bloco de uma rede ME (cabo, terminal, interface, drive...) liga o Arsenal à rede no lugar de um baú: as espadas são lidas de tudo o que a rede guarda (só leitura: nada é extraído, injetado nem gasta energia). A rede precisa estar ligada e a segurança dela precisa deixar o jogador extrair; sem energia, sem permissão ou com o bloco quebrado a magia avisa e não conjura. A lista não é memorizada: é lida de novo ao começar e ao disparar.
- Tudo o que cita tipos do AE2 fica em `AE2ArsenalCompat` (dependência opcional, como o `AE2OtherworldCompat`); sem o AE2, ou com uma API diferente, só os baús funcionam. Opção `Arsenal_ME_Network` (false: só baús).

## CR-46 — 01/12/2026 (Arsenal dos Reis, etapa 4b: salto, sons e sem círculo de afinidade)

- O Arsenal deixa de mostrar o círculo e a atmosfera de conjuração por afinidade que as outras magias têm: só os portões dele.
- Salto: ao canalizar, em pé no chão e com o céu livre (pelo menos 8 blocos), o conjurador sobe até 22 blocos com a asa Arcana, paira até a chuva cair e desce devagar, sem dano de queda (cancelar também faz descer). O jogo do próprio conjurador move o jogador (pacote `ARSENAL_LIFT`); o servidor decide, evita o chute por flutuar e o dano de queda. Não vale no criativo, voando ou montado. Opção `Arsenal_Lift_Height` (0 desliga).
- Sons próprios do Arsenal (feitos com earshot, sem ElevenLabs): portões, coro da canalização que sobe de tom, disparo, oito rajadas, descida da gigante, estrondo final e uma camada extra para a Infinita. Opção cliente `Arsenal_Sounds`.

## CR-46 — 01/12/2026 (Arsenal dos Reis, etapa 4: a última espada e a gigante)

- Depois da chuva a última espada de cada portão sobe para uma tempestade e uma espada gigante cai sobre o ponto mirado: dourada (só visual) ou, com a Espada do Infinito da Avaritia no baú, a própria Infinita desenhada pelo ícone. A Infinita fica fora da chuva e, no impacto, aplica o golpe do próprio item (`hitEntity`) a quem está num raio de 30 blocos e pode ser atingido; chefes morrem salvo `Arsenal_Spare_Bosses`.
- A gigante dourada (sem a Infinita) também causa dano: um último golpe tão forte quanto a chuva, num raio de 22 blocos, metade atravessando a armadura. Opções `Arsenal_Giant_Damage_Percent` e `Arsenal_Giant_Radius`.
- Opções `Arsenal_Infinity_Radius` e `Arsenal_Spare_Bosses`.

## CR-46 — 01/12/2026 (Arsenal dos Reis, etapa 3: dano)

- Ao soltar o botão depois dos 8 s, a chuva causa dano em 8 ondas em quem está no campo (14 a 116 blocos à frente, 66 de cada lado): cada alvo leva o ataque de todos os tipos de espada somados, no mínimo 500, sem teto, e metade de cada onda atravessa armadura, Proteção e Resistência. O golpe de cada espada dispara uma vez por alvo, numa cópia.
- Poupados: o conjurador, criativo, time, animais domados, invocações, Custom NPCs, PvP desligado e o que mods de proteção proíbem. O dano devolvido não chega ao conjurador, e ninguém é empurrado.
- Opções `Arsenal_Damage_Multiplier`, `_Min_Damage`, `_Max_Damage`, `_Piercing_Percent`, `_Max_Targets`, `_Spare_Tamed` e `_Powers`.

## CR-46 — 01/12/2026 (Arsenal dos Reis, etapa 2: portões e chuva)

- Visual do Arsenal dos Reis: câmera à frente do conjurador durante os 8 s, parede de até 440 portões que se abre do centro para as bordas, e aos 8 s a chuva de até 1.320 espadas com os ícones dos itens do baú. Calculado a partir de uma semente: nenhuma espada é entidade; quem está num raio de 220 blocos vê. Opções `Arsenal_Quality` e `Arsenal_Camera`.
- Depois do disparo, o botão ainda apertado não começa outro canal.
- Os 8 s são o mínimo: passados eles, os portões esperam abertos e a magia só dispara quando o botão é solto (antes dos 8 s, cancela sem cobrar).
- Ainda sem som e sem dano.

## CR-46 — 01/12/2026 (Arsenal dos Reis, etapa 1)

- Nova magia Golden, o Arsenal dos Reis (componente 103): descoberta, receita, ligação a um baú (agachado, botão direito), canalização de 8 s com barra, custo próprio (20.000 de mana, 700 de burnout, qualquer forma), recarga de 5 min (15 com a Espada do Infinito) e opções `Arsenal_*` no config. Nesta etapa ainda não há portões, chuva nem dano.
- Só se lança canalizando o item de magia; livro de magias, runas e zonas recusam.
- Nome CR-46 mantido; identificar pelo SHA-256.

## CR-46 — 01/12/2026 (magias de Projétil: duração e Teleguiado)

- Com o Playground, a magia de Projétil não envelhecia: não expirava e o Teleguiado nunca ativava. A contagem saiu de `onUpdate`, onde a modificação do Playground a pegava.
- Teleguiado refeito (misturava graus e radianos): vira até 60 graus por tick a 0,4 bloco por tick.
- Agora expira em 5 s; sem "Alvo Não Sólido" atravessa a água. Magia devolvida pela Mão Arcana recomeça quiques e perfurações.
- Conferido em servidor dedicado com Playground CR3 e CR4. Nome CR-46 mantido; identificar pelo SHA-256.

## CR-46 — 01/12/2026 (Mão Arcana, fase 6A: magias em voo)

- Apara magias de Projétil de outros conjuradores, o míssil do Playground e a pedra de chefe; devolve como suas. Custo 25 + um quarto da mana; no máximo 6 s na mão.
- Magias de teleporte, que levam itens ou derrubam o jogo só se apagam (`Telekinesis_Spells_Not_Returned`).
- Foice e braço de chefe não são agarrados nem levados pelo portal de Recall.
- Servidor e jogadores precisam do mesmo jar. Nome CR-46 mantido; identificar pelo SHA-256.

## CR-46 — 01/12/2026 (Mão Arcana, fase 5: projéteis)

- Com a mão vazia e o botão segurado, apara projéteis do jogo vindos da frente (flecha, bolas de fogo, caveira do Wither, bola de neve, ovo, poção, TNT acesa); segura parados e devolve como seus. Soltos, apagam. `Telekinesis_Projectiles=false` desliga.
- Custom NPCs não levam dano nem fogo pelo que a mão devolve.
- Corrigido: engasgadas curtas faziam a mão soltar o que segurava.
- Nova entidade: servidor e jogadores precisam do mesmo jar. Nome CR-46 mantido; identificar pelo SHA-256.

## CR-46 — 01/12/2026 (Mão Arcana, fase 4: impacto, efeitos, sons e Compêndio)

- O que é arremessado machuca quem acerta; criaturas também se machucam ao bater. O modificador Dano soma ao impacto. Custom NPCs não levam dano; PvP e times valem.
- Rastro no voo, onda, poeira do bloco atingido, faíscas e tremor no impacto; anel ao agarrar.
- Seis sons próprios (`arsmagica2:tk.*`), com zumbido contínuo enquanto segura.
- Página de Telecinese no Compêndio (pt_BR e en_US) com a Mão Arcana.
- Novo pacote e sons: servidor e jogadores precisam do mesmo jar. Nome CR-46 mantido; identificar pelo SHA-256.

## CR-46 — 01/12/2026 (Mão Arcana, fase 3: blocos)

- A Mão Arcana arranca blocos cheios e simples, segura, coloca onde cair e arremessa (o bloco quebra onde bate). Soltar perto de onde saiu devolve ao lugar.
- Não pega blocos com dados, líquidos, inquebráveis ou mais duros que `Telekinesis_Max_Block_Hardness` (10). `Telekinesis_Blocks=false` desliga. Respeita proteção de spawn e os eventos de quebrar e colocar.
- Quem segura sai, o servidor fecha ou o chunk descarrega: o bloco volta ao lugar.
- Itens ao lado do ponto mirado têm preferência sobre o bloco.
- Corrigido: clarão roxo no olho ao agarrar com a Mão Arcana.
- Nova entidade e textos: servidor e jogadores precisam do mesmo jar. Nome CR-46 mantido; identificar pelo SHA-256.

## CR-46 — 30/11/2026 (Mão Arcana, fase 2: jogadores, mão na tela e aura)

- Na primeira pessoa o braço aparece no lugar do feitiço da Mão Arcana, com aura; estende ao canalizar, sente o peso e empurra no arremesso. Na terceira pessoa quem segura levanta os braços.
- A aura sai da mão, corre até o alvo e envolve o alvo no formato do corpo, com espirais e anéis.
- Agarra jogadores (`Telekinesis_Players`: `pvp` padrão, `consent`, `off`): no máximo 4 s, escape com 6 pulos, 6 s de imunidade, queda sem dano quando solto, dano moderado no impacto quando arremessado. Criativo, Distorção Astral, Reflexo de Magia e proteção de terreno impedem.
- Aviso na tela de quem está preso. Novo pacote: servidor e jogadores precisam do mesmo jar.
- A Mão Arcana não mostra o círculo de canalização das outras magias (01/12).
- Nome CR-46 mantido; identificar esta compilação pelo SHA-256.

## CR-46 — 30/11/2026 (Telecinese: Mão Arcana, fase 1)

- Canal + Telecinese agarra o que está na mira: uma criatura ou um punhado de itens e experiência, que flutua seguindo a mira, com peso (os grandes atrasam e gastam mais mana). A rodinha aproxima ou afasta; o botão de ataque arremessa; soltar larga com o embalo. Mirando em nada, puxa itens como antes. Outras formas não mudaram.
- Alcance 16 blocos (+6 por Range, até 40); Velocidade adicionada arremessa mais forte.
- Não agarra jogadores (próxima fase), Custom NPCs, chefes, veículos, montarias com alguém, animais domados por outro, o que mods de proteção não deixam atacar, nem criaturas maiores que `Telekinesis_Max_Size` (volume 8). `Telekinesis_Hand=false` volta ao antigo.
- Um feixe curvo liga a mão ao alvo, na cor da magia; outros jogadores veem.
- Corrigido: a distância da Telecinese ajustada pela rodinha chegava ao servidor como zero.
- Nome CR-46 mantido; identificar esta compilação pelo SHA-256.

## CR-46 — 30/11/2026 (Voo: batidas das asas)

- As asas remam: dobram no punho e juntam as penas ao subir, abrem inteiras ao descer (todas as seis).
- Pular no ar e decolar dão uma batida forte na hora, com som; ao pousar a asa balança e se ajeita (mais forte numa descida rápida). Os outros jogadores veem.
- O aviso das batidas vai pela rede: servidor e jogadores precisam do mesmo jar.
- Nome CR-46 mantido; identificar esta compilação pelo SHA-256.

## CR-46 — 30/11/2026 (Voo de lado)

- Voando só com A ou D, o corpo fica quase em pé e inclina cerca de 30° para o lado; a asa de fora sobe e empurra com batidas fortes, a de dentro baixa e recolhe um pouco; a câmera inclina uns 6°.
- De lado a velocidade é de cerca de 11 b/s (antes 18), com arranque rápido. Com W junto continua a 18 b/s, e a inclinação aparece nas diagonais.
- Vale para as seis asas e para os outros jogadores. `Flight_Camera_Roll` 0 tira a inclinação da câmera.
- Nome CR-46 mantido; identificar esta compilação pelo SHA-256.

## CR-46 — 30/11/2026 (Voo: cabeça, embalo, câmera e rasante)

- Voando deitado ou mergulhando, a cabeça olha para onde o jogador olha.
- Embalo: o mergulho acumula velocidade (até o teto) e ela continua depois, sumindo aos poucos no voo reto e sendo trocada por altura ao subir. Vale no voo livre; no planar a velocidade do mergulho também dura mais.
- Em 3ª pessoa a câmera recua com a velocidade (até 2 blocos) e se aproxima na freada (`Flight_Camera_Distance`, 0 desliga).
- Rasante no chão: voando rápido e baixo, saem pedaços do bloco, uma nuvem de poeira na cor dele, neve na neve e o som de passos do bloco. `NoGFX` desliga.
- Nome CR-46 mantido; identificar esta compilação pelo SHA-256.

## CR-46 — 30/11/2026 (Voo: asa de Terra em blocos)

- Cavernas, desertos, mesas, montanhas e colinas agora dão a asa de Terra (antes, a arcana).
- A asa é feita de 52 blocos só visuais com a textura do chão onde o Voo foi ligado (grama com a cor do bioma, areia, pedra, argila, folhas...); nenhum bloco sai do mundo. Líquidos e blocos que não são cubos dão pedra; ligada no alto, usa o bloco do bioma (pedra em caverna).
- Os blocos saem do chão e se encaixam (2 s), batem mais devagar (2,7 s), reagem a pairar, frear, mergulhar e curvar, e desmoronam quando o Voo acaba. Veios alaranjados, runas e lascas caindo; `NoGFX` tira só a magia.
- `Flight_Wing_Biomes` aceita `terra`.
- Nome CR-46 mantido; identificar esta compilação pelo SHA-256.

## CR-46 — 30/11/2026 (Voo: correções de multiplayer)

- Corrigido: quem desligava o Voo longe de outro jogador continuava aparecendo com asas para ele ao voltar.
- Corrigido: relogar ou trocar de dimensão voando derrubava o jogador (o Minecraft zera o voo no modo sobrevivência); agora continua voando, parado no ar.
- Nome CR-46 mantido; identificar esta compilação pelo SHA-256.

## CR-46 — 30/11/2026 (Portal de Recall, fases 1 a 3)

- Recall e Fenda (Rift) no mesmo estágio abrem um portal de 2 × 3 blocos até a marca: com Self, à frente do conjurador; com Toque ou Projétil, sobre o bloco acertado. Em outra entidade o Recall continua instantâneo; separadas, as duas magias não mudaram.
- Leva 1 s para abrir e dura 10 s (cada Duração soma 5 s, até 30 s). Um por jogador; fecha se o dono morrer ou sair. Não é salvo no mundo.
- O dono atravessa andando; os outros jogadores, agachados (`Portal_Others`: sneak, free, team, none). Mobs, itens e montarias não passam.
- Outra dimensão com a mesma exigência do Recall (Cross-Dimensional Intervention, ou Ender + Nether), com as mesmas travas para cada viajante (Distorção Astral, mundo dos sonhos do Witchery, montaria).
- Foto do destino: ao lançar Mark, o jogo fotografa a sua vista (sem HUD, mão nem efeitos de conjuração) e o portal mostra essa imagem ao dono, como uma janela. Fica só no computador, em `am2portal`, uma por mundo ou servidor. Os outros jogadores, e quem não tem foto, veem o redemoinho; com `NoGFX` não há foto.
- O portal normal tem 10 × 12 blocos; cada Radius o aumenta (13 × 16, 17 × 20 e 22 × 26, até três). Lançar agachado abre o pequeno, de 2 × 3. Sem espaço, abre no maior tamanho que couber (até 2 × 3). Os grandes têm a base afundada, dá para atravessar voando e levam até 2,5 s para abrir.
- Mana: a magia de portal custa 1000 de base, com qualquer forma; Radius e Duração multiplicam esse valor e componentes extras (como as Intervenções) somam o próprio custo. Magias já criadas passam a custar o novo valor.
- A foto passa a ser tirada com campo de visão de pelo menos 95° (pisca uma vez ao lançar Mark) e se curva como uma lente nas beiradas, sem esticar.
- Borda roxa fina; com a foto, sem redemoinho nem brilho sobre a imagem, que vai até a borda.
- Itens, orbes de experiência, flechas e outros projéteis e mobs atravessam o portal, também para outra dimensão. Não passam Custom NPCs, chefes, veículos, montaria com alguém em cima, baú da fenda, boneco de treino e o que for maior que o portal. Projéteis saem um pouco acima do chão. Cada tipo pode ser desligado (`Portal_Items`, `Portal_Projectiles`, `Portal_Mobs`). Até 20 por tick; ao ir para outra dimensão, a guia de um animal cai no lado de origem.
- Travessia com imersão: o jogador sai virado para a direção em que olhava ao lançar Mark (marque de novo para marcas antigas), mantém a velocidade com que entrou (inclusive voando) e, no lugar da tela de carregamento, vê a foto do destino sumindo aos poucos (sem foto, um véu na cor do portal; com `NoGFX`, nada). Flechas, itens e mobs saem com o movimento virado do mesmo jeito.
- Corrigido: perto de terreno (comum no Nether), o portal grande pulava para cima de um bloco na tela depois de 3 s e parecia sumir, mas continuava teleportando no lugar original.
- Sons próprios do portal (abrir, zumbido enquanto aberto, atravessar e fechar), feitos em código com o banco do earshot, sem ElevenLabs.
- Os brilhos do portal agora esmaecem de verdade (antes cada faixa saía numa cor só).
- Faíscas na cor do portal sugadas para ele, ondulação na superfície onde algo atravessa e um tremor curto de câmera quando um portal grande abre perto (nada disso com `NoGFX`; poucas faíscas com efeitos baixos).
- Compêndio (PT e EN): o portal está explicado em Retornar, com um aviso em Armazenamento em Fenda.

## CR-46 — 29/11/2026 (Custom NPCs imunes às magias)

- Magias do Ars Magica, de qualquer nível, não afetam Custom NPCs (CustomNPC+): sem componentes, dano, efeitos, empurrões, explosões nem raios de magia. Vale também para Whirlwind, Blood Vortex, gravidade, nota musical e poça de poção do AM2 Playground.
- Opção `Spells_Ignore_Custom_NPCs` (padrão ligada; quem decide é o servidor).
- Blocos que uma magia deixa no mundo (fogo, lava) continuam agindo como blocos comuns.
- Nome CR-46 mantido; identificar esta compilação pelo SHA-256.

## CR-46 — 28/11/2026 (Occulus "Olho Astrolábio")

- Occulus remasterizado trocado: olho safira com íris âmbar e pálpebras, sobre uma base dourada com quatro cristais.
- Em volta, desenhado por código: círculo de runas no chão, disco no prato, coluna de luz, anel inclinado, oito runas flutuando e brilhos. Ficam mais fortes e rápidos com um mago por perto; somem além de 32 blocos, no inventário e com `NoGFX`.
- Na mão, o Occulus remasterizado fica enquadrado como um bloco comum (antes aparecia cortado à direita); na primeira pessoa fica um pouco mais alto e girado, com o olho voltado para quem segura.
- Só visual: bloco, GUI e estilo `Classic_Models` não mudaram. O gerador antigo `tools/generate_occulus.py` ficou obsoleto.
- Nome CR-46 mantido; identificar esta compilação pelo SHA-256.

## CR-46 — 27/11/2026 (Plano de evolução)

- Servidor: aprender habilidades, o cofre de voz, os rituais e os disfarces passam a ser conferidos no servidor, sem confiar no que o cliente envia.
- Mesa de Inscrição: modificadores genéricos, lista atualizada na hora e custo do altar mostrado no HUD. Grimório, Compêndio 3D e guia de rituais.
- Roda radial do Livro de Feitiços (segure Alt esquerdo) para escolher a magia sem abrir o livro.
- Cinemáticas dentro do AM2.5 (antigo mod AMCinematics): primeiro livro, Fusão com o Mundo, ritual difícil e comando `/cinema`. Configuração em `config/amcinematics.cfg`; se o mod antigo estiver instalado, as cinemáticas do AM2.5 ficam desligadas.
- Primeira vitória sobre cada Guardião mostra uma cena curta com as cores e partículas daquele Guardião.
- Modelos 3D remasterizados: Oculus (olho em lente que segue o jogador), Mesa de Inscrição e Livro Arcano dos Guardiões. A opção `Classic_Models` volta aos modelos originais.
- Testado em jogo no teste-ars e no Forbidden Series - Teste 6.5; a carga do AM2.5 na abertura passou de cerca de 3,7 s para 4,2 s.

## CR-45 — 25 e 26/11/2026

- Magia por voz: talento Ressonância Vocal (nível 90), Aura Vocal com cofre pessoal de 8 magias, reconhecimento de voz no próprio PC e integração opcional com o Akashic Voice (Silêncio também silencia o microfone).
- Corrigido: a conjuração por voz parava depois de trocar de dimensão até a Aura ser aberta de novo. O servidor reenvia o cofre ao jogador após a viagem.
- Corrigido: o servidor aceitava do cliente a lista completa de habilidades e pontos. Agora só aceita pedidos para aprender uma habilidade, que continuam conferidos contra os pontos.
- Nome CR-45 mantido; identificar esta compilação pelo SHA-256 do Actions. Testado em jogo no Forbidden Series - Teste 6.5 e no teste-ars.

## CR-45 — 21/11/2026

- Novos visuais de Zone, AoE e canalização, atualizações do Tornado, do Bate-Estacas e da Bússola.
- Burnout excessivo aplica Silêncio por 30 segundos. Escudo de Mana pode resistir ao efeito.
- Recall entre dimensões, escala do personagem no Futura3D e proteção contra a nova Telecinese do Wizardry.
- Corrigida a identificação do jogador pelo Escudo de Mana no respawn. Recall respeita a passagem do Witchery entre corpo e espírito. Blocos lançados por Tornado consultam a proteção de colocação do Forge ao cair.

## CR44 — Sobrecarga sem morte (21/11/2026)

- Burnout excessivo agora causa Silêncio por 600 ticks, sem dano, Wither, raios, teleporte ou morte direta. Custos e recuperação de exaustão permanecem.
- O setter usado por dados salvos/sincronização apenas limita valores; punição pertence ao custo real via addBurnout. Pulsos não renovam a duração: nova ocorrência exige recuperar até80% e intervalo600ticks. Silêncio existente é preservado.
- Documentação de exaustão atualizada no Compêndio PT/EN. Alteração somente AM2.5, mantendo os mods separados e CR44.

## 21/11/2026 — CR44: corpo encolhido com Futura3D

- Corrigido o corpo que permanecia grande enquanto o nome e a caixa diminuíam. O AM2.5 aplica sua escala na matriz do renderizador substituto opcional, incluindo armadura/localizadores, sem editar o Futura3D.
- Mantidos animações, física, câmera e renderização vanilla. Integração sem dependência obrigatória, idempotente, validada nos dois binários locais do Futura3D. Resultados em docs/SHRINK-FUTURA-CR44.md e relatório da tarefa.

### Recall com intervenções dimensionais — CR44 — 2026-11-21

- Recall passa a reconhecer apoios dimensionais na etapa ativa da magia e usa a dimensão e as coordenadas da marca do conjurador como destino para jogadores.
- As intervenções usadas como apoio não executam seus teleportes próprios; a transferência só é confirmada após sucesso da etapa, preservando validações e bloqueios opcionais dos addons, independentemente da ordem dos componentes.
- Transferência ao final do tick, sem portais/plataformas ou escala de coordenadas, com validação de marca/dimensão, expiração da fila, respeito a Distorção Astral, montarias e Escudo de Mana. Retorno do End e recusa de spawn recebem tratamento próprio; flags de sonho do Witchery são opcionais e reversíveis em falha.
- Recall na mesma dimensão e rituais existentes preservados. Compatibilidade inteiramente no AM2.5, sem editar ou exigir o Playground em disco. Guia PT/EN com quatro folhas e sem revelar receitas de descobertas Silver.

### Mana Shield: proteção por mana e remoção dos efeitos visuais — CR44 — 2026-11-20

- Removidas a cobertura corporal, a camada de primeira pessoa, a textura exclusiva e os clarões/partículas de impacto do escudo; ícone e duração preservados.
- Proteção independente da poção, controlada no servidor, com valores I–V de 50 / 37,5 / 25 / 17,5 / 12,5 mana por ponto de dano efetivo. Frações, absorção parcial e regeneração normal preservadas.
- Resistências adicionais: efeitos negativos e controle (1% da mana máxima, mínimo25), desarme coberto (2%, mínimo50), dissipação coberta (5%, mínimo100) e morte direta coberta (25%, mínimo250). Escritas da mesma origem/categoria no mesmo tick compartilham uma taxa; dano é cobrado separadamente.
- Guardas comuns de vida, efeitos, fogo, movimento e morte; compatibilidade pontual com desarme do Witchery, telecinese do Wizardry e os despachantes do PlayerAPI usados pelo Galacticraft. Nenhum JAR estrangeiro é alterado no disco.
- Leite, dissipação própria, teleportes próprios reconhecidos, inventário e custo intencional de vida do Life Tap preservados. Dissipação sem mana encerra a proteção; aplicações novas de poção por addons continuam reconhecidas.
- Life Tap contra um alvo protegido só devolve mana pela parcela de vida efetivamente paga; conjuração própria mantém seu custo em vida, sem desativar a proteção de outras entidades durante o ataque.
- Nove folhas do Compêndio em português e inglês explicam custos, funcionamento e limites. Sistemas privados de outros mods e escrita direta em campos podem contornar os pontos interceptados; não há promessa de imunidade universal.

### Guia do Tornado e descoberta nível 90 — CR44 — 2026-11-20

- Página do Tornado expandida em português e inglês com folhas curtas, títulos coloridos e quebras nativas do Compêndio: escala F1–F5, modos Solar/Lunar, elementos, modificadores, dano, terreno, formas e renovação.
- Descoberta de Magias Douradas passa a exigir nível mágico 90 no servidor; avisos do Oculus e texto do Compêndio atualizados. Guardiões, Silver de Ofensa e habilidades já aprendidas preservados.
- Velocidade Acrescentada incluída na lista de modificadores do Tornado. Jogabilidade do vórtice preservada.
- Modificadores do Tornado organizados em linhas na folha direita, incluindo os adicionais presentes no pack, sem atravessar o texto da folha esquerda.

### Oculus: remoção da borda externa — CR44 — 2026-11-20

- Removido o contorno externo extra das habilidades Golden, que aparecia branco e espesso. Moldura original do ícone, cores de disponibilidade, requisitos e aprendizagem preservados.

### Limpeza dos círculos antigos — CR44 — 2026-11-20

- Retirados 101 recursos sem referências dos antigos círculos, liberando aproximadamente 13,2 MB no JAR.
- Modelos verticais, paletas e efeitos atmosféricos mantidos. Nenhuma alteração de código ou de regras das magias.

### Círculos verticais Mahou — CR44 — 2026-11-20

- Substituídas as três rotas antigas dos círculos por geometria vertical dos 16 modelos aprovados, com atlas e runas próprios por afinidade/SuperTier.
- Afinidades normais limitadas às camadas de 9m e 18,5m; a camada principal de 32m e seu halo pertencem aos SuperTiers.
- Centro aberto, sem manequim, discos preenchidos ou pilar central; abertura progressiva com ponta luminosa e partículas restritas às bordas.
- Geometria validada e preparada uma vez, fases completas reutilizadas no desenho; limites de distância/conjuradores e captura de posição corporal mantidos.
- Efeitos atmosféricos dos SuperTiers preservados. Nenhuma mudança em custos, dano, progressão, Playground ou Segundo Cérebro.

### Agrupamento de drops do Tornado — CR44

- Drops de terreno e de quebras vizinhas síncronas passam pelo consolidador existente.
- Loot permanece no chão para empilhar; a física do vórtice processa criaturas e blocos físicos, preservando os debris visuais.
- Nenhum item antigo do mundo é removido por esta atualização.

### Correções do Tornado e reintegração da Bússola — CR44 — 2026-11-19

- Tornado considera somente os componentes e modificadores da etapa executada;
  Speed não conta mais como Radius no cálculo F1–F5. Prévia e servidor seguem a mesma etapa.
- Conjurações de donos diferentes não se fundem; atualizações do mesmo dono
  preservam a duração vigente. Falha de criação de efeito é propagada ao componente.
- Movimento, homing, fogo, poções e arcos verificam PvP e equipe antes de atingir jogadores.
  Colisão de blocos arremessados não contorna PvP desligado ou proteção de equipe.
- Tentativas recusadas de alteração/spawn também consomem o orçamento por ciclo,
  evitando amplificação de callbacks em áreas protegidas ou sob veto de entidades.
- Alterações de terreno, gelo e fogo verificam proteção de spawn e BreakEvent.
  Blocos valiosos só são removidos após a entidade correspondente ser aceita e estar viva.
- Tromba d'água mantém orçamento de ar por alvo enquanto ele permanece afetado;
  a reposição normal de ar em terra não elimina o progresso. Imunidades respiratórias,
  mortos-vivos e golens são respeitados; dados temporários são descartados.
- Parcela principal respeita armadura, com penetração mágica de25%/40% nos níveis altos.
  Tipos elementais e construtores antigos preservam resistências dos guardiões
  e o comportamento das outras magias. Mana, receitas e multiplicação por AoE preservadas.
- Reintegradas as correções das dimensões/metadata, filtros e prévias da Bússola
  validadas em18/11, sem perder o Tornado e seus efeitos visuais.
- Nome CR44 preservado; identificar esta compilação pelo SHA-256 da entrega.


### True Soulbound anti-dupe contra mobs ladrões — CR44 — 2026-11-18

- `TrueSoulboundHandler`: adicionada purga genérica (cacheada por classe) de itens
  True Soulbound roubados para inventários internos de mobs (`ItemStack[]`, `IInventory`
  e campos escalares mutáveis `ItemStack`, como `BandP.MymainInventory` do OreSpawn).
- Executada no resgate imediato (`reconcileLiveInventorySnapshot` num raio de 16 blocos),
  em `onLivingUpdate` e em `onNonPlayerLivingDeath` (`EventPriority.HIGHEST`, antes de
  `dropFewItems`), impedindo que mobs que descartam NBT ao dropar (como o Criminal)
  dupem livros/itens True Soulbound vazios ao morrer.

### Prévias visuais das estruturas na Bússola — CR44 — 2026-11-18

- Substituído o ícone genérico de bússola na lista de `GuiAstralCompass` por
  miniaturas isométricas `24×24` exclusivas de cada estrutura (102 texturas `256×256`
  em `textures/gui/compass_previews/` cobrindo Vanilla, AM2, os 16 Pylons + 6 ruínas
  do ChromatiCraft, Wizardry, Thaumcraft, os 47 construtores do OreSpawn e Twilight Forest).
- Adicionado painel lateral de prévia nítida com dica visual de reconhecimento
  (`am2.astral_compass.desc.*` em `en_US`/`pt_BR`) e modal de zoom expandido até
  `256×256` ao clicar na prévia, no botão `+` ou com duplo clique na linha.

### Intervalos de pedidos no servidor — CR44 — 2026-11-17

- Bate-estacas: o intervalo mínimo de cinco ticks entre tentativas de início
  também vale após parar o teste ou falhar por falta de espaço. Tentativas
  rejeitadas durante o intervalo não adiam o próximo início permitido.
- Bússola: buscas rejeitadas também respeitam o intervalo de vinte ticks,
  registrado antes das verificações de progressão e da descoberta do catálogo.
  Alvos inexistentes não podem repetir essa leitura a cada tick. Rejeições
  continuam sem custo de mana; cancelamento e consulta do catálogo preservados.
- Acrescentado probe descartável de regressão para servidor dedicado com dois
  jogadores simulados, criação/remoção de manequins, pedidos repetidos, recuperação
  após os intervalos e buscas pela fila com cobrança exata de mana.
- Nome CR44 mantido. Índice de 8.192 locais e demais mods não alterados.


### Apresentação dos instrumentos — CR44 — 2026-11-17

- Novas poses de primeira/terceira pessoa da bússola e renderer de item próprio
  para o bate-estacas, separado do modelo colocado no mundo.
- Ícones vetoriais próprios de inventário/hotbar: bússola com agulha e pedestal
  de medição com núcleo luminoso, sem depender da miniatura do modelo completo.
- Telas internas com painel e botões de instrumentos, cabeçalhos próprios e
  leitura do medidor. Presets/alternâncias acompanham o estado sincronizado.
- Ajustes de posição/escala/transparência preservados. Sem edição de meshes,
  texturas, mecânica, protocolos, custos ou outros mods. Apenas assemble; teste
  visual em jogo fica com o usuário. Nome CR44 mantido.

### Desenho exclusivo da HUD da Bússola — CR44 — 2026-11-17

- Substituída somente a renderização da HUD por mostrador circular de navegação:
  rosa dos ventos e pontos cardeais orientados pelo jogador, agulha de duas faces,
  contrapeso e marca externa do alvo. Paleta azul escura/ciano com metal dourado.
- Mantidos os limites 264×96, posição/tamanho/transparência e seus controles.
  Informações continuam presentes; origem/estado podem ocupar duas linhas.
- Estado visual próprio para alvo em outra dimensão ou ponto já alcançado.
  Sem mudanças em busca, mana, rituais, modelos ou outros mods.
- Somente assemble, sem execução do jogo ou testes nesta etapa; mantido CR44.

### Localização ChromatiCraft na CR44 — 2026-11-17

- Incluídos pylons de qualquer cor e por cor, consultando PylonGenerator.colorCache
  e tiles existentes em chunks carregados, sem alterar o ChromatiCraft.
- Corrigida a rejeição de ruínas V33 com SUCCESS e generatedLocation nula:
  coordenada exata pelo controlador carregado ou região aproximada pelo cache,
  com altura desconhecida em vez de assumir Y=0 real.
- Novo adaptador opcional com leituras limitadas, snapshots e indicação de
  região aproximada em GUI/HUD/histórico. Suporte à exclusão do alvo regional.
- Apenas compilação, sem testes ou abertura do jogo nesta etapa. Mantido CR44.

### Melhorias da localização de estruturas na CR44 — 2026-11-17

- Índice aceita alturas negativas, distingue posições verticais e usa consultas
  por tipo com snapshots reutilizados, mantendo o limite de 8.192 registros.
- Vilas e templos consultam diretamente candidatos por região, sem varrer todos
  os chunks nem alterar o RNG do mundo. Geradores são coletados uma vez por busca.
- Raios de 2.000/5.000/10.000 blocos, aplicados também aos registros conhecidos;
  Encontrar outra ignora o alvo autenticado atual e mantém o custo normal.
- Recuperação adicional de bounding boxes já existentes nos caches de geradores
  MapGenStructure. Não há varredura física ou geração de chunks para recuperação.
- Etapas e contagem de verificações no cliente, origem registrada/prevista/bioma
  no alvo e histórico compatível com os registros anteriores. Timeouts explícitos.
- Detecção de capacidades do servidor: controles novos dependem de suporte;
  consultas básicas conservam o formato anterior quando necessário.
- Apenas `assemble`, sem testes ou execução do jogo a pedido do usuário.
  Detalhes em `docs/BUSSOLA-BUSCA-CR44.md`; nome CR44 preservado.

### Melhorias da Bússola Astral na CR44 — 2026-11-17

- Lista com nome legível, mod de origem, dimensão de busca e filtros por mod e
  dimensão; traduções PT-BR/inglês para 56 estruturas opcionais.
- Favoritos com ordenação prioritária e histórico local dos últimos 12 alvos por
  mundo/servidor/jogador, limitado a 32 contextos. Histórico não concede alvos.
- Estado da busca confirmado pelo servidor, cancelamento pela mesma fila validada
  e interface que permanece aberta durante a consulta. Sem mudança no custo,
  nível, orçamento compartilhado ou concessão de permissões.
- Engrenagem para posição, tamanho e transparência da HUD, com arraste e prévia.
  HUD mostra origem, dimensão com nome e altura quando conhecida.
- Somente compilação nesta entrega, sem testes automatizados nem execução do
  jogo, por solicitação explícita do usuário. Mantido o nome CR44.

### Correção adicional da CR44 — 2026-11-17

- Bússola Astral: o serviço de pedidos passa a iniciar tanto no servidor integrado
  quanto no dedicado. Antes, no singleplayer a interface ficava com as oito entradas
  básicas, mesmo quando o servidor conhecia estruturas dos mods.
- Registro compartilhado em `CommonProxy.init`, sem duplicar handlers, canais ou
  alterar os limites e requisitos das buscas. Nome e versão CR44 preservados.
- Teste de regressão do ciclo de inicialização e reprodução da interface em cópia
  descartável do Forbidden Series. Consulte `docs/BUSSOLA-CATALOGO-CR44.md`.

## 1.6.11-LE-CR44 — 2026-11-16

- Arcane Striker & Manequim Arcano: corrigida a captura de dano para evitar perda de precisão IEEE-754 (`DUMMY_BASE_HEALTH = 1024.0F` com delta capturado diretamente em `setHealth` dentro de `damageEntity`), adicionado popup de dano no cliente e sincronização imediata com a máquina.
- Corrigido o ciclo de vida do manequim: liberado `setDead()`, verificação contínua `isExpectedDummy(this)` e trava anti-duplicação ao iniciar o teste.
- Remodelado o bloco do Arcane Striker para um pedestal 1×1×1 sólido (`arcane_striker_machine.bbmodel`) com spawn do Manequim diretamente em cima `(x+0.5, y+1.0, z+0.5)` e atualização do Compêndio + traduções.

## 1.6.11-LE-CR43 — 2026-11-16

- Bússola Astral: validação estrita, fila no tick do servidor, busca incremental,
  limites compartilhados e confirmação de mana/nível/dimensão antes do resultado.
- Predição vanilla sem alterar o RNG ou os geradores ativos; suporte a listas de
  geradores e leitura do centro das estruturas persistidas, descartando vilas inválidas.
- Integrações opcionais: 46 construtores do OreSpawn Remastered, torres Wizardry,
  seis tipos no cache do ChromatiCraft, três geradores Thaumcraft e adaptador
  Twilight Forest. Índice próprio, limitado e separado por dimensão.
- Campo comum da bússola compatível com a remoção de membros do lado cliente no dedicado.
- Corrigido o mapeamento herdado da AnimationAPI no JAR de produção; novo
  verificador para dez classes de IA, prevenindo `setMutexBits`/métodos sem mapeamento.
- 33 testes locais e nove verificadores passaram; dedicado com 196 JARs externos,
  dez guardiões, busca, cobrança e rejeição de pedidos inválidos. Sem cliente remoto
  ou teste de carga. Os 1.679 modelos/texturas da base foram preservados.
- [Suporte, limitações e reprodução](docs/BUSSOLA-ASTRAL-CR43.md).

## 1.6.11-LE-CR41 — publicações anteriores

- Arcane Striker e alvo invocado, ritual da Bússola Astral com modelo 3D,
  interface e HUD; True Soulbound, integração Otherworld/AE2 e recursos visuais.
- Corrigido o identificador da bússola no Compêndio e adicionado o catálogo
  de receitas de rituais ao NEI. Essas alterações já constavam no histórico Git.

## 1.6.11-LE-CR40 — 2026-11-11 — publicada na branch `correcoes`

- **CR40 (Otimização de FPS em Starfall e Storm + Lightning):** tabela estática pré-computada de seno/cosseno (`GLOW_COS`/`GLOW_SIN`, 24 segmentos) em `CastingAtmosphereVFX`, redução de spawn e limite de 22 cometas ativos por conjurador em Starfall, refatoração de `astralStar` para billboarding em diamante de 18 vértices, anéis de impacto com tabela pré-computada e redução de passos/vértices na nuvem e funil 3D de tempestade.
- **CR39 (Expansão do solo e Câmara Estelar de Starfall):** camada dupla aditiva incandescente nos círculos de solo de Starfall (`CastingCircleVFX`), ondas de choque terrestres aos 40 ticks (25 m) e 80 ticks (37,5 m), 12 nós estelares na Fase 2, 24 nós + 24 espículas radiais na Fase 3 e 16 fitas verticais ascendentes de 76 blocos ligando o círculo de 75 m ao portal celeste (`renderStarfallChamberAndShockwaves`).
- **CR38 (Abertura do portal e cometas 3D):** abertura sincronizada do portal estelar em 4 estágios (`getStarfallPortalProgress`: 0–16, 16–40, 40–80 e 80–100 ticks) acompanhando o crescimento dos círculos, e cometas balísticos 3D inclinados com histórico de rastro de 8 pontos (`drawAnimeComet3D`).
- **CR37 (Pilar celestial e portal cósmico de Starfall):** pilar vertical exclusivo de 76 blocos (`renderStarfallCelestialBeam`) conectando o conjurador ao portal de até 96 m de diâmetro (`drawAstralSky`), com dupla hélice, anéis ascendentes e impactos com coluna luminosa.
- **CR32–CR36 (Céus elementais estilo anime e correção de Storm + Lightning):** descargas horizontais ramificadas no Firestorm, placas hexagonais fragmentáveis no Blizzard, textura `anime_storm_cloud_cr34.png` e funil volumétrico 3D compartilhado entre carga e `OrbitalStormVFX` (`renderActiveStormCanopy`), resolução de IDs deslocados (`+1000`) em `hasAnyComponent` (incluindo Storm + Lightning + modificadores Lunar) e conversão do Starfall para portal circular no zênite.

## 1.6.11-LE-CR31 — 2026-11-09 — local, não publicada

- Nuvem, funil, espirais e olho da CR30 preservados exclusivamente em Storm +
  Lightning. Os outros quatro tipos têm formas próprias.
- Firestorm com oito rios de lava e doze ramificações, fluxo amarelo animado e
  pingos; Blizzard com placas fraturadas; Starfall com fendas; Lunar com eclipse.
- Raio das quedas de 36 para 64 blocos, maior frequência e quantidade. Até 384
  grandes quedas, 96 impactos e 40 raios, com opções reduzidas e limites por jogador.
- Todas as 1.660 imagens e as regras de magia preservadas. Sem alteração no
  Playground ou AM2 Archmage. Dedicado e Forbidden descartáveis aprovados, com
  raio real 63,984 blocos e pico 384. Detalhes em `docs/CEUS-ELEMENTAIS-CR31.md`.

## 1.6.11-LE-CR30 — 2026-11-09 — local, não publicada

- Coberturas de nuvens em espiral, funil, olho e fissuras coloridas no céu; auroras
  astrais, frentes de nevasca e motes elementais. Progressão pelas três fases.
- Mais quedas e impactos maiores, mantendo limites globais e por conjurador.
  Nuvens do mesmo elemento próximas compartilham uma cobertura.
- Até três coberturas desenhadas, 192 quedas, 64 impactos e 24 raios. Clarões com
  intervalo global; opções reduzidas/mínimas respeitadas; pausa congela o efeito.
- Preservadas todas as imagens e a restauração exata do clima. Sem alteração no
  Playground, AM2 Archmage ou nas regras de magia.
- Dedicado e Forbidden descartáveis aprovados; carga real de 192 quedas e dez
  capturas das cinco famílias. Detalhes em `docs/ATMOSFERA-APOCALIPTICA-CR30.md`.

## 1.6.11-LE-CR29 — 2026-11-09 — local, não publicada

- Corrigidas partículas que desapareciam no primeiro tick por falta de controlador.
  Quedas de fogo, gelo e estrelas usam formas próprias maiores e rastros.
- Impactos agora acompanham a chegada ao solo; início no terceiro círculo.
- Atualização por tick, limites globais e por conjurador, terreno apenas em chunks
  carregados e posições independentes da câmera livre.
- Clima visual em três fases, restaurando os quatro valores naturais ao fim de
  cada quadro. Raios cosméticos não criam entidades ou dano.
- Preservadas as 1.660 imagens, paletas e regras de magia. Sem mudança no Playground
  ou AM2 Archmage. Dedicado e bateria funcional no Forbidden aprovados.
- Regressão de famílias, impactos, clima, cancelamento e opções gráficas, com
  capturas individuais opcionais. Detalhes em `docs/ATMOSFERA-E-QUEDAS-CR29.md`.

## 1.6.11-LE-CR28 — 2026-11-09 — local, não publicada

- Círculos de conjuração e partículas usam a posição real interpolada do corpo,
  capturada antes do render do mundo, corrigindo o deslocamento até a câmera livre.
- Limites de distância usam corpo e câmera separadamente; cache fraco limpo no
  unload. Sem dependência de Freecam, Playground ou outros addons.
- Preservadas as paletas por afinidade, tradução e correção do menu de teclas
  presentes na CR27 recebida nesta revisão, além das 1.660 imagens.
- Regressão opcional com Freecam 2.3.1, onze afinidades, Mesa de Inscrição no
  servidor e categorias de teclas com traduções iguais. Dedicado e Forbidden
  descartáveis aprovados. Detalhes em `docs/FREECAM-E-AUDITORIA-CR28.md`.

## 1.6.11-LE-CR27 — 2026-11-09 — local, não publicada

- Círculos de conjuração reutilizam a análise da magia por quatro ticks, sem
  reconstruir livros e varas a cada quadro.
- Emissão de partículas limitada por tick e pelas opções gráficas do jogo,
  evitando multiplicação conforme o FPS.
- Orçamento de oito conjuradores por quadro, prioridade ao jogador local,
  distância máxima de 96 blocos e descarte de efeitos fora da câmera.
- Proteções para definições visuais excessivas e afinidades inválidas; cache
  fraco limpo ao sair do mundo e fases reiniciadas ao reconjurar.
- Todas as 1.660 imagens PNG da CR26 recebida foram preservadas byte a byte.
- Nova regressão descartável de VFX com oito conjuradores e cinco arquétipos,
  mantendo os testes do livro e do servidor. Nenhuma alteração no Playground.


## 1.6.11-LE-CR26 — 2026-11-09 — local, não publicada

- Integradas as animações locais do livro e do círculo de conjuração que estavam
  somente na versão experimental do teste-ars.
- Livros comuns e do Guardião Arcano abrem e fecham suavemente; páginas animadas
  e glifo da afinidade ficam visíveis durante a conjuração.
- Corrigidos o enquadramento em primeira pessoa, a posição do braço e o tamanho
  e orientação do livro em terceira pessoa. O inventário do Guardião mantém o
  modelo anterior.
- Abertura respeita a tecla de uso configurada, inclusive em livro vazio; em
  jogadores remotos usa o indicador sincronizado de utilização.
- Estado visual limpo ao sair do mundo e iluminação restaurada após os efeitos.
- Mantida a versão de compatibilidade 1.6.7 no metadado estático para preloaders
  legados; versão real CR26 preservada no Forge, na tela de mods, no nome do JAR
  e no campo maintenanceVersion. Sem alteração ou dependência nova de addons.
- Mantidas as correções de servidor da CR25. Detalhes e limites em
  `docs/LIVRO-ANIMADO-CR26.md`.

## 1.6.11-LE-CR25 — 2026-11-09

- Criação de efeitos de área e fusões de Explosion, Lightning e Storm protegida
  contra conjurador ausente, usando o contexto neutro nativo do mod.
- Efeitos sem dono usam ID -1; efeitos com conjurador preservam sua identidade.
- Versão do Forge e dos metadados alinhada com o nome CR25 do JAR.
- Verificações de manutenção passam a inspecionar o JAR reofuscado jogável,
  com uma nova barreira contra modelos gráficos no handler comum do servidor.
- Incluída regressão executável em servidor dedicado e cópia descartável de um
  modpack. Resultados e limites: `docs/CORRECAO-SERVIDOR-CR25.md`.

## 1.6.11-LE-CR24 — 2026-11-07/08

- Reformulação dos efeitos de Firestorm, Blizzard, Starfall, Grow, Explosion,
  Lightning Strike, Storm e Mana Shield, com fusões e novos limites de Wave.
- Métodos de modelos e renderização de armaduras isolados no cliente para
  corrigir o carregamento em servidores dedicados.
- Cálculo de duração sincronizada e acesso a Solar/Lunar protegidos contra
  conjurador nulo; removidos auxiliares internos envolvidos em falhas de carga.
- As compilações intermediárias conservaram o mesmo sufixo CR24. Para identificar
  uma delas, consulte o commit e o checksum da execução correspondente do CI.

## 1.6.11-LE-CR23 — 2026-11-05

- Velocidade de animacao do bater de asas do Dragao do End e da Galinha reduzida pela metade, tornando o movimento suave e visualmente natural.
- Velocidade de rotacao das 12 hastes orbitais do Blaze reduzida pela metade.
- Fisica de queda lenta (slowfall continuo sem dano de queda) aplicada tanto para Galinha quanto para Blaze enquanto transformado.
- Adicionado som autentico de pulo do slime (mob.slime.big) acionado a cada salto do jogador disfarcado.
- Renderizador dedicado de ilusao para Slime (RenderIllusionSlime) com textura otimizada de alta claridade: camada externa translucida em gelatina cristalina e olhos/boca destacados com contraste perfeito e visualizacao nitida em qualquer angulo ou iluminacao.
- Orientacao e rotacao da face do slime sincronizadas com a visao da camera/jogador (incluindo visao em terceira pessoa selfie F5).
- Posicionamento aprimorado de itens empunhados (como varinhas) ao lado do corpo do slime, sem colidir ou cortar o cubo.
- Pagina inicial da Caixa de Ilusoes no Arcane Compendium atualizada para exibir instrucoes diretas de uso e principais catalisadores ja na primeira pagina de forma bilingue (pt-BR e en-US).

## 1.6.11-LE-CR22 — 2026-11-05

- Expansão da Box of Illusions para suporte completo a criaturas vanilla do Minecraft via catalisadores, sem dependência de mods externos.
- Dragão do End em miniatura (0.18x) transformável com Ovo de Dragão, com asas batendo e articulação contínua.
- Animações autênticas para criaturas: batimento de asas em queda para galinhas e morcegos, rabo e postura sentada ao agachar para lobos, órbitas de varas de blaze, compressão de pulo em slimes e movimento de tentáculos em lulas.
- Sistema de áudio do mob com sons de dano, morte e ambiente controlados, com cooldown mínimo de 30 segundos para sons ociosos e volumes amigáveis, evitando poluição sonora.
- Reversão instantânea para humano via Shift + Clique Direito e compêndio arcano atualizado com lista bilíngue de catalisadores.

## 1.6.11-LE-CR21 — 2026-11-05

- Estabilização da Box of Illusions em servidores multiplayer, evitando reinfecção de skins antigas por pacotes de outros clientes.
- Renderização correta do item na mão do jogador em todas as transformações de criaturas e skins maid.

## 1.6.11-LE-CR20 — 2026-11-04

- Vara Arcana verifica jogador e item na mão antes de escolher o ícone lançado,
  evitando o crash ao desenhá-la com a mão vazia ou sem jogador disponível.
- Shrunken usa uma única redução visual no renderer, ancorada nos pés, sem
  escalar novamente a posição do jogador em relação à câmera, e reduz o tamanho
  final a um quarto do tamanho normal (2x menor que o tamanho anterior).
- Jogadores remotos conservam offset zero; apenas o cliente local ajusta seu
  offset de visão. Alterar e restaurar o tamanho preserva os pés e a interpolação.
- Câmera em primeira pessoa acompanha a redução proporcional da altura; eventos
  de salto deixam de avançar a transição como se fossem ticks adicionais.
- Mudanças nativas do AM2.5; Playground e o addon do Cérebro permanecem separados.

## 1.6.11-LE-CR19 — 2026-11-03

- Rotina das molduras do Compêndio separa estados e filas do cliente e servidor,
  impedindo a tarefa do cliente de consultar molduras do mundo do servidor.
- Entradas concorrentes são enfileiradas, e a busca da receita consulta somente
  chunks já carregados. O mundo descarregado libera seus registros pendentes.
- Criação do Compêndio continua no servidor. A API sem argumentos foi preservada
  para addons; os ticks nativos informam seu lado explicitamente.
- Correção nativa do AM2.5, sem dependência nova do Playground ou do Cérebro.

## 1.6.11-LE-CR18 — 2026-11-02

- Engrenagem no menu do giz abre os ajustes de posição, tamanho e transparência
  do fundo da HUD (0% a 100%), preservando a leitura dos textos.
- Painel pode ser arrastado; botões de tamanho vão de 50% a 150%, com ajuste
  automático para caber na tela. Restaurar volta ao canto superior esquerdo e 100%.
- Preferências locais persistem ao fechar o menu, sem modificar o item ou enviar
  configurações de interface ao servidor. Fundo e estilo da CR17 preservados.

## 1.6.11-LE-CR17 — 2026-11-02

- HUD do giz fixada no canto superior esquerdo, com margem de oito pixels de
  interface no topo, preservando a adaptação da altura a janelas menores.
- Fundo azul-escuro e sombra mais transparentes; textos, runas e bordas mantêm
  o contraste. O menu da CR16 e os controles do giz são preservados.

## 1.6.11-LE-CR16 — 2026-11-02

- Menu do Giz do Arquiteto Arcano no mesmo tema azul-escuro da HUD, com bordas
  luminosas, runas nativas do Wizard Chalk e destaque para o ritual selecionado.
- Botões de navegação, rotação, limpeza e montagem usam o novo tema. Rótulos
  longos têm tooltip; os controles se ajustam a janelas menores.
- A página é ajustada ao redimensionar a janela, evitando páginas vazias no fim
  do catálogo. A primeira abertura mostra a página do ritual selecionado.
- Seleção e ações continuam usando o mesmo protocolo e as mesmas permissões.
  Projeção no survival; montagem automática apenas no criativo.
- Compilação e verificações locais concluídas. Menu testado em cliente integrado
  sem Playground e com Playground corrigido, incluindo troca de mensagens,
  seleção, rotação, limpeza, nova âncora, montagem criativa e janela pequena.

## 1.6.11-LE-CR15 — 2026-11-02

- HUD do giz com painel azul-escuro, runas do Wizard Chalk, barra de progresso
  e seções para materiais, reagentes e condições de ativação.
- Posicionamento lateral e adaptação a resoluções menores. A HUD respeita a
  opção de ocultar a interface do jogo.
- Validada em clientes com e sem Playground e em cópia descartável do
  Forbidden Series, preservando a instância original.

## 1.6.11-LE-CR14 — 2026-11-02

- Catálogo do giz ampliado para 41 modelos nativos, cobrindo as variantes dos
  rituais. Seleção e projeções verificadas em cliente e servidor.
- Pesquisa da mesa de inscrição aceita tanto o nome traduzido quanto o nome
  em inglês das formas, componentes e modificadores, inclusive termos parciais.
- Preservada a independência entre AM2.5 e Playground.

## 1.6.11-LE-CR13 — 2026-11-02

- Removidos do núcleo o contador cinza adicional do Oculus, a mensagem de
  descoberta e a regra da CR4 que reservava compras Silver somente a talentos.
  Esses ajustes pertencem à manutenção opcional do Playground.
- O AM2.5 sozinho conserva sua interface e suas regras nativas. Conhecimentos,
  saldos salvos e os métodos públicos originais não são removidos.
- Mantida a correção da leitura do quarto saldo do protocolo nativo: o upstream
  já transmitia os quatro saldos e possuía o tipo Silver, mas lia somente três.
- Mantida a API opcional World Fusion da CR5 por compatibilidade com extensões
  já distribuídas. Sua presença não exige Playground; a iniciação continua nativa.
- O verificador do JAR exige sincronização dos quatro saldos e rejeita a volta
  de contador, tooltip e política de compra específicos do addon no núcleo.
- Preservadas as correções de magias, Bless, giz e Compêndio, inclusive as APIs
  genéricas de categorias e entradas da CR12.

## 1.6.11-LE-CR12 — 2026-11-01

- Extensão cliente permite registrar categorias opcionais no Compêndio,
  preservando a ordem e os tipos originais e rejeitando nomes duplicados.
- Registro de entradas completas permite páginas próprias de estruturas e
  guias de addons, sem substituir entradas ou aliases existentes.
- Arcane Engineering usa essa extensão; nenhum conteúdo desse addon é incluído
  no AM2.5. Os testes de manutenção e localização existentes foram preservados.

## 1.6.11-LE-CR11 — 2026-11-01

- Corrigido o escurecimento do Compêndio ao visualizar criaturas como Mana
  Creeper e Earth Elemental: a prévia não deixa o lightmap ativo no desenho do livro.
- Estado gráfico, matrizes e cache de iluminação restaurados após cada modelo,
  mantendo as prévias e a rotação das criaturas.
- Teste gráfico reproduz a falha na CR10 e valida a correção em cliente mínimo
  e no modpack completo, incluindo navegação de volta ao texto e ao mundo.

## 1.6.11-LE-CR10 — 2026-11-01

- Tradução completa PT-BR do Compêndio: 535 entradas e 474 descrições não vazias,
  com IDs, receitas, controladores e marcações de paginação preservados.
- Categorias, título, rotação e receitas sem formato passam a usar a localização.
- Reabrir o livro após trocar o idioma do jogo ou recarregar recursos atualiza
  textos e entradas opcionais, preservando flags de descoberta e novidade por ID.
- Inglês original preservado. A tradução adicional do Playground é fornecida
  por pacote de recursos, sem alterar o JAR do addon.
- Testes de cliente integrado alternam EN/PT/EN e verificam páginas e progresso.

## 1.6.11-LE-CR9 — 2026-11-01

- Mana Regen deixa de inverter a regeneração em níveis altos: a redução do tempo
  cresce 25%, 50%, 75% e chega ao teto de 90% no nível IV ou superior.
- O denominador da regeneração nunca fica abaixo de um tick, evitando divisão por
  zero ou recuperação negativa. Os eventos e talentos do Playground são preservados.
- Bless preserva efeitos benéficos quando não consegue melhorá-los ou não tem
  orçamento, e só remove a versão anterior após construir a substituição.
- Corrigida a diferença entre amplificador zero-based de PotionEffect e nível
  one-based do construtor BuffEffect, impedindo a perda de um nível na reaplicação.
- Bless passa a compartilhar o orçamento de amplificação entre os buffs.
- Haste e Frost Slow acima do nível III mantêm o modificador de atributo mais
  forte implementado, em vez de ficar sem bônus na aplicação direta.
- Teste de cliente integrado cobre a drenagem anterior e as correções, incluindo
  a preservação dos talentos Archmage/Atronach e do auxiliar usado por Curse.

## 1.6.11-LE-CR8 — 2026-11-01

- Compatibilidade opcional do giz com rituais registrados e infusões de buffs do
  Playground, usando as estruturas e ingredientes reais expostos pela API.
- Mantidos os 30 rituais nativos; entradas opcionais são acrescentadas ao catálogo
  e a seleção passa a persistir por ID, sem depender da posição de outros mods.
- O pedido do menu inclui esse ID; pacotes antigos continuam limitados aos índices
  dos rituais nativos. Registro e execução no servidor integrado da CR7 preservados.
- Variantes do addon respeitam seus grupos preenchidos, incluindo desenhos
  espelhados. Grupos padrão vazios não são usados como desenho.
- Região dos reagentes adaptada, Phylactery preenchida e poções verificadas sem
  consumir itens ou alterar o suporte de poções.
- Contenção lateral exigida antes de montar Liquid Essence; fogo central requer
  Netherrack sob ele. O painel informa essas preparações.
- Rituais com suspeita de falha de ativação original apresentam aviso; a ferramenta
  mostra a preparação e não altera a execução do addon.
- Testes em servidor completo, sem integrações e sem addon, além de cliente real
  com navegação, variantes e montagem do desenho do portal.

## 1.6.11-LE-CR7 — 2026-10-31

- Corrigido o desenho do Giz do Arquiteto Arcano que ficava preso na seleção
  anterior em mundos de um jogador. O registro do processador da fila estava
  somente na inicialização do servidor dedicado, substituída pelo proxy cliente.
- O processador agora é registrado uma vez no caminho comum de inicialização,
  atendendo tanto o servidor integrado quanto o dedicado.
- Confirmados no cliente real: troca de ritual e páginas do menu, rotação,
  limpeza do centro, marcação por clique vanilla e montagem criativa.
- Novo verificador de CI impede regressão do registro comum. O teste de servidor
  dedicado usa o evento real de tick em vez de drenar a fila diretamente.

## 1.6.11-LE-CR6 — 2026-10-31

- Novo Giz do Arquiteto Arcano, reutilizável, com receita usando Nether Star,
  Wizard's Chalk, Sunstone, Moonstone, essências arcanas, cinzas arcanas e runa.
- Menu para escolher rituais nativos descobertos, girar o desenho e marcar o
  centro; projeção de blocos, região dos reagentes e lista de faltantes.
- Montagem da estrutura disponível exclusivamente no criativo, validada pelo
  servidor e sem ativar o ritual. Survival continua usando os materiais normais.
- A conferência do guia não consome nem modifica reagentes no chão.
- Instruções em português e inglês no Arcane Compendium.

## 1.6.11-LE-CR5 — 2026-10-31

- Novo evento de servidor `WorldFusionEvent` permite estender o ritual de World
  Fusion, interceptando sua execução e informando uma conclusão alternativa.
- Sem uma extensão que trate o evento, a execução original permanece igual.
- O evento permite validar pré-requisitos e materiais extras antes de consumir
  os reagentes normais. Compras Silver continuam limitadas a talentos.

## 1.6.11-LE-CR4 — 2026-10-31

- Pontos Silver livres compram somente talentos, conforme a regra escolhida
  pelo mantenedor; formas, componentes e modificadores Silver não podem ser
  comprados no Oculus com esse saldo.
- A regra vale também no tratamento do pedido de compra no servidor.
- Descobertas e recompensas que ensinam habilidades diretamente continuam funcionando.
- O Oculus informa que habilidades Silver sem compra dependem de descobertas
  ou recompensas especiais. Conhecimentos já salvos não são removidos.

## 1.6.11-LE-CR3 — 2026-10-31

- Corrigida a leitura do quarto saldo de pontos (Silver) no pacote de sincronização
  que o servidor já enviava. O cliente antes atualizava apenas azul, verde e vermelho.
- Acrescentado o contador de pontos Silver, em cinza, abaixo do vermelho no Oculus.
- Acrescentada verificação do campo de sincronização e do contador no JAR de CI.
- Preservadas as correções anteriores de conjuração, Solar/Lunar, AoE, Zone e Wave.

Os pontos Silver continuam obedecendo às regras de aprendizagem e persistência
existentes. Esta mudança não cria pontos automaticamente nem altera pré-requisitos.

## 1.6.11-LE-CR2 — publicação em 2026-10-31

Base: DrParadox7/ArsMagica2, tag `v1.6.11-LE`, commit
`20e52f3e5160af2af4ae47ef3f98415f2c19cf35`.

### Travamento e processamento de área

- Lunar valida propriedades ausentes, capacidade de mana inválida e resultados
  NaN/infinito, retornando um modificador neutro nesses casos.
- Zone processa a aplicação da magia apenas no servidor, evitando a repetição
  desse trabalho no cliente observador.
- AoE sanitiza o raio, rejeita valores não finitos e mantém um teto defensivo de
  64 blocos para o valor processado.
- AoE evita repetir suas partículas em aplicações subsequentes do mesmo efeito.

Essas mudanças visam o travamento/tela branca observado com combinações como
Projectile + Zone + AoE + Lunar + Radius. Não são uma correção geral para todos
os crashes de um modpack.

### Solar e Lunar

- Solar escala pela capacidade máxima de burnout, tomando 991 como referência,
  em vez de exigir que a barra de burnout atual esteja cheia.
- Lunar escala pela capacidade máxima de mana, com referência de aproximadamente
  57.114, e usa uma curva de força equivalente à do Solar.
- O crescimento do raio foi suavizado; no caso de referência com três cópias,
  o AoE chega a aproximadamente 20,8 blocos, abaixo de 21.
- Uma, duas e três cópias de cada modificador concedem respectivamente 1/3, 2/3
  e o bônus completo. Cópias adicionais não ampliam esse teto.
- Quando Solar e Lunar aparecem juntos em magia com AoE ou Zone, Lunar é removido
  apenas da cópia temporária usada na conjuração. Solar continua funcionando e a
  magia armazenada no item permanece intacta.
- Sem AoE ou Zone, a regra anterior não remove Lunar.

### Lightning Strike, Explosion e Dig

- Limite compartilhado de três conjurações válidas por janela fixa de 200 ticks
  (10 segundos a 20 TPS), iniciada pela primeira conjuração.
- Uma conjuração contendo mais de um desses componentes conta uma vez.
- Tentativas bloqueadas não devem cobrar mana/reagentes; o bloqueio ocorre na
  verificação central anterior ao disparo.
- Canalização mantida conta como um uso, sem confundir conjurações normais.
- Aviso com o componente identificado e o tempo restante, limitado para evitar
  repetição excessiva de mensagens.
- Lightning Strike evita raios duplicados no mesmo bloco no mesmo tick para o
  mesmo lançador e magia, preservando raios nos blocos distintos da área.
- Zones com Lightning Strike ou Explosion têm intervalo de 30 ticks por pulso
  (1,5 segundo a 20 TPS); Dig conserva a frequência normal da Zone.
- O ajuste do intervalo da Zone atualiza tanto o contador atual como o máximo.
- Lightning Strike e Explosion usam duas partículas por aplicação em vez de cinco.

### Wave e documentação

- A Wave percorre no máximo 128 blocos, considerando velocidade e duração.
- Velocidade inválida ou acima do limite é tratada; a largura da onda continua
  determinada pela magia e seus modificadores.
- As páginas relevantes do Arcane Compendium foram atualizadas em inglês e
  português para explicar os limites e o comportamento de Solar/Lunar.
- Bless continua habilitado: o bloqueio temporário experimentado anteriormente
  não faz parte deste arquivo CR2 publicado.

### Estado da publicação

As fontes recuperadas da manutenção foram publicadas sobre a base LE. A importação
do auxiliar de limite na classe Zone foi completada na fonte. O JAR da release é
o arquivo de teste anterior, sem uma reconstrução completa pelo Gradle nesta etapa.
Consulte [VALIDACAO-CR2.md](docs/VALIDACAO-CR2.md) para os limites dessa verificação.
