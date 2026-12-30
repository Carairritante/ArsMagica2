# Modo Diretor do AM2

Use uma cópia de teste, de preferência em terreno plano e livre. No **Criativo em mundo solo fechado**, fique no chão e abra o chat. O comando é registrado no cliente. A câmera começa pausada e o jogador continua no lugar. A simulação do mundo pode continuar.

| Comando | O que abre |
|---|---|
| `/amdiretor lista` | Cenas disponíveis em config/amcinematics/scenes |
| `/amdiretor chegada 104` | Pouso na arena |
| `/amdiretor planeta 332` | Compressão máxima na cena do planeta |
| `/amdiretor disputa 95` | Disputa solo, um tick antes de soltar |
| `/amdiretor ajuda_natureza 34` | Gesto de Natureza isolado |
| `/amdiretor <nome> [tick]` | JSON pelo nome sem extensão. Tenta também o prefixo orathion_ |
| `/amdiretor sair` | Encerrar a prévia local |

## Controles

| Tecla | Função |
|---|---|
| Espaço | Reproduzir ou pausar. No fim, reiniciar |
| ← e → | Pausar e voltar ou avançar um tick |
| Shift esquerdo + ← ou → | Saltar para a pose anterior ou seguinte |
| ↓ e ↑ | 0,25×, 0,5×, 1× ou 2× |
| Home e End | Início e fim |
| [ e ] | Marcar o primeiro e o último tick do trecho |
| O | Alternar repetição inclusiva. Buscar fora da seleção desliga a repetição |
| C | Soltar a câmera ou voltar ao enquadramento do roteiro |
| WASD, PgUp/PgDn, IJKL | Na câmera livre, deslocar, subir ou descer e girar. Shift esquerdo acelera |
| G e Y | Mostrar articulações e rastros dos 12 ticks anteriores |
| P | Ligar ou desligar novas emissões PARTICLES do roteiro |
| V | Alternar atores da cena e efeitos de tela |
| N | Alternar tremor da câmera roteirizada |
| R | Reler o JSON local como versão B e pausar |
| B | Alternar entre A, a cena inicial em memória, e B, a última leitura válida |
| H | Alternar ajuda |
| Backspace | Sair. A tecla configurada para pular também funciona |

Se outra função do modpack ocupar uma tecla, teste com o atalho conflitante liberado. O Modo Diretor não altera os atalhos salvos.

## Primeiro ensaio

1. Entre com `/amdiretor planeta 327`. Marque o início com **[**. Avance 11 vezes com **→** e marque o fim com **]**.
2. Ative **O**, pressione **↓** duas vezes e use **Espaço**. Observe a passagem de 329 a 332. Desligue os efeitos com **V** e o tremor com **N**.
3. Pause. Ative **G** e **Y**. Use **C** e recue com **S** até enquadrar as solas e as mãos. Compare a base no contato e na recuperação.
4. Guarde uma cópia do JSON antes de editar. Altere o arquivo local orathion_planeta.json, salve e pressione **R**. Use **B** no mesmo tick. Uma falha de leitura preserva a cena em memória. O comando não grava arquivos nem recupera versões anteriores no disco.
5. Saia e abra `/amdiretor chegada 104`. Inspecione o contato dos pés de perfil. As solas calculadas pela pose original podem atravessar a referência de chão. Confirme na renderização antes de ajustar.

## Como ler o desenho

Na linha do tempo, azul marca poses, roxo marca cortes e laranja marca inícios de fade ou tremor. O cursor é branco e o trecho fica verde quando a repetição está ativa.

Ciano indica o lado direito do personagem e rosa o esquerdo. A linha dourada projeta o centro de massa estimado sobre o plano de apoio original. Os rastros laranja indicam as palmas e os amarelos, as solas. O desenho segue a faixa **pose** do jogador principal. É uma aproximação de autoria. A corrida vanilla, skins alternativas, o balanço de itens, equipamento, a segunda faixa e braços do chefe não são reconstruídos pelo esqueleto.

O relógio controla o roteiro, sem rebobinar o mundo. Sons e partículas já emitidos podem terminar. O comando não aciona o ritual, os portais, os minijogos, a sustentação em rede ou a entrada coordenada dos amigos. O céu e o terreno do mundo atual continuam como fundo. O ensaio omite o remanejamento da arena, mudança de horário e chuva, raios de entidade e loops de áudio do chefe. Use `/orathion treino` para a sequência integrada.

## Roteiro de validação no jogo

- Testar abertura, pausa, repetição, salto ao fim e saída com o inventário. Conferir mouse, controles, perspectiva, céu e renderização do jogador.
- Recarregar um JSON inválido e depois outro mais curto. Conferir preservação da versão válida e limite da duração.
- Alternar câmera e efeitos em um plano aberto e durante o clarão. Comparar as duas versões sem mudar a câmera livre.
- Abrir para LAN durante o ensaio e verificar encerramento. Confirmar recusa no Survival e em servidor remoto.
- Voltar ao treino e conferir que o comando normal continua com seus eventos e controles.

A [direção de cutscenes](../.agents/skills/anime-cutscene-director/SKILL.md) inclui as regras de atuação, o roteiro em ticks e a revisão de poses.

## Ensaio de corpo inteiro da etapa 3

Em um mundo solo no Criativo, use `/amdiretor impulso 14`. A cena de 36 ticks é independente da luta e fica em `config/amcinematics/scenes/impulso.json`. A primeira abertura começa pausada no contato. Ative **G** e **Y**, pressione **Home** e **O** e use **Espaço**. A tecla **↓** duas vezes permite estudar o movimento a 0,25×.

| Ticks | Personagem | Ação | Pose | Curva | Câmera e efeitos |
|---|---|---|---|---|---|
| 0–9 | Mago | Preparar | Quadril afunda e gira, peito torce, mão direita recua | easeInOutQuint | Corpo inteiro e luz crescente na palma |
| 10–11 | Mago | Acumular tensão | Base escalonada, tronco inclinado e cotovelo dobrado | inOut | Pequena mudança do ponto de interesse |
| 12–14 | Mago | Disparar | Pelve inicia, peito e braço aceleram em sequência | easeInExpo | FOV de 43° para 47°, poeira no apoio, som e tremor |
| 15–17 | Mago | Sustentar o impacto | Mãos, tronco e pés na pose de contato | inOut | Manter o ponto de contato legível |
| 18–20 | Mago | Passar do alvo | Inclinar o peito e estender mais o braço | easeOutBack | Começar a abrir o plano |
| 21–36 | Mago | Recuperar | Estabilizar a base, recolher o braço e voltar à guarda | spring e easeOutCubic | Apagar a luz e retornar à câmera de abertura |

### O que observar

- **G** mostra o alvo da sola quando o apoio está completo. Verde indica distância até 0,01 bloco. Vermelho indica erro maior. Verifique a linha entre o alvo e a posição alcançada. É uma medida do modelo matemático.
- **Y** mostra a trajetória do punho. A palma avança da lateral até o centro do golpe. O brilho acompanha o anexo right_hand durante a torção.
- Compare os ticks 14 e 17 com **V** e **N** desligados. A pausa visual mantém o contato por três ticks sem suspender o mundo.
- Para comparar A/B, altere apenas um valor na cópia de teste. Por exemplo, troque delay de 0.24 para 0 na chave 9, recarregue com **R** e alterne com **B** no tick 5. Guarde o original antes de editar.

As cenas antigas usam seus valores anteriores. Ao escrever novas poses, consulte os [canais e alvos das pernas](../.agents/skills/anime-cutscene-director/references/rig-calibration.md) e as [curvas de movimento](../.agents/skills/anime-cutscene-director/references/easing-and-timing.md). O centro da sola segue um alvo local, sem consultar colisão do terreno. Para degraus, informe a altura. O joelho da IK dobra no máximo 145° e a perna conserva o comprimento. Se o alvo ficar vermelho, ajuste a distância do pé, a altura ou a trajetória da pelve.

## Etapa 4 · A queda do planeta

O roteiro de 442 ticks mantém a disputa no tick 338. O tempo que o jogador leva para segurar o escudo se soma à duração da cena. As reações usam os valores recebidos do servidor. Nenhuma pose altera o custo de mana ou o resultado.

| Ticks | Personagem | Ação | Pose | Curva | Câmera e efeitos |
|---|---|---|---|---|---|
| 263–270 | Mago | Firmar a base | Pé esquerdo à frente, pelve baixa, tronco em oposição | easeInOutQuint | Plano baixo em três quartos |
| 271–292 | Mago | Abrir o escudo | Pernas estendem primeiro, braços sobem com atraso | easeInExpo e spring | Dois fluxos se juntam acima das mãos |
| 293–328 | Mago | Receber o peso | Levar a pelve à frente e ceder nos cotovelos | inOut | Plano geral e volta ao corpo no 319 |
| 329–335 | Mago | Absorver a queda | Comprimir até 332, segurar por três ticks | easeOutCubic | Som, poeira nos dois apoios, clarão curto e redução de FOV |
| 336–338 e pausa | Mago e aliados | Resistir | Respiração, carga assimétrica, recuperação ao receber ajuda | easeOutCubic e camada contínua | Nos últimos 16 ticks da ação de um aliado ativo, mostrar a reação do mago |
| 339–364 | Mago | Reunir força | Sair da sustentação em nove ticks e comprimir outra vez | inOut e easeInOutQuint | Aproximar o quadro na preparação |
| 365–372 | Mago | Repelir | Estender pernas, tronco e braços em sequência e segurar de 369 a 372 | easeInExpo | Abrir FOV, poeira e tremor breve |
| 373–442 | Mago | Recuperar | Baixar braços com inércia e retomar a base | spring e easeOutCubic | Plano geral da subida |

### Validação na cópia de teste

1. Confira se o JSON local contém a chave de apoio dos pés no tick 268. A instalação preserva roteiros editados. Se a cópia descartável usar uma cena antiga, guarde o arquivo fora da pasta de cenas e reinicie para instalar o roteiro do JAR.
2. Em Criativo solo sem LAN, examine o trecho 319–372 com `/amdiretor planeta 319`. Compare 332 e 335 com **G**, **Y**, **V** e **N**. O diretor percorre o roteiro sem a disputa.
3. Com permissão de operador, use `/orathion treino planeta`. Ao aparecer a instrução, segure **Usar item**, solte por cerca de um segundo e volte a segurar até concluir. Confira se o corpo cede e se recupera sem escorregar.
4. Em outro treino, use `/orathion treino ajuda:mana,terra`. Segure **Usar item** durante a disputa. Confira se a tela quase se parte antes de cada amigo, se a magia dele a fecha e a volta da câmera ao mago. O papel veterano leva a outro desfecho, por isso foi omitido aqui.

## Etapa 5 · Corte do veterano

O veterano é o aliado que já concluiu o ritual. Durante a disputa ele só observa. A participação dele no corte, os custos de mana e a duração dos atos continuam sob controle do servidor. Os oito papéis têm efeitos maiores, com o mesmo número de correntes, pilares, raízes e raios. As colunas de água e gelo se alargam longe das mãos. A copa alcança 34 blocos de raio, os pilares ganham 55% de largura e as raízes 50%. A corrente de mana se abre entre as palmas. O vórtice e os arcos elétricos ocupam uma área maior da cúpula.

Na ajuda de mana, a câmera separa as duas silhuetas a partir do tick 37. O plano de reação começa no 68 e o mago começa a recuperar a postura no 70. Na Terra, uma onda no chão liga as bases dos personagens entre os ticks 64 e 84.

| Ticks do corte | Personagem | Ação | Pose | Curva | Câmera e efeitos |
|---|---|---|---|---|---|
| 0–97 | Mago | Segurar a segunda descida | Ceder no 97 | easeInExpo | Os dois mundos de longe até 66 e mergulho até a arena |
| 98–186 | Mago e veterano | Um cede, o outro observa | Veterano com as mãos nas costas e a cabeça se erguendo | inOut | Costas do veterano em 131, rosto em 161 |
| 187–252 | Veterano | Juntar a mana | Abrir a guarda, baixar a pelve e recolher a mão direita | inOut | Correntes até a palma, plano da mão em 239 |
| 253–260 | Veterano | Cortar | Cruzar a mão em diagonal no 257 e sustentar | easeInExpo e easeOutCubic | Traço na tela, som e tremor |
| 268–300 | Planeta | Partir-se | Fenda no céu e primeiro vão | easeOutCubic | Impacto, negativo e plano inteiro do planeta |
| 306–358 | Veterano | Mais cinco cortes, em 306, 322, 336, 348 e 358 | Um golpe por corte, alternando o lado | easeOutExpo | Cada corte com a sua fenda |
| 368–415 | Planeta e veterano | Silêncio | Pedaços se afastando, mãos de volta às costas em 405 | inOut | Miolo aceso à mostra |
| 416–460 | Planeta | Explodir | `burst` espalha a crosta | linear | Vista de longe, com o mundo do jogador inteiro |
| 461–512 | Mago e veterano | Respirar | O veterano olha para o mago | inOut | Do chão, com a crosta caindo |

O ator `slash` com `meta` igual a 1 é o primeiro corte, e o último ponto com `open` 0 define o disparo. Os outros cinco têm `meta` 2 e se abrem direto no céu. O planeta começa a se separar no ponto anterior ao primeiro `split` maior que zero. `tilt` e `yaw` viram o plano, e `pos` diz por onde ele passa. A linha na tela segue o último trecho do gesto projetado pela câmera do roteiro. A opção `Slash_Impact_Frames` desliga a alteração de cor, as linhas de velocidade e o deslocamento da imagem. O tremor roteirizado é independente.

- Use `/amdiretor corte 240` no Criativo solo sem LAN. A segunda faixa recebe um dublê local. Com **V** e **N** desligados, examine a mão em 250, 254, 257 e 260. Reative os efeitos para conferir a fenda em 268 e cada corte até 358. Backspace encerra e remove o dublê.
- Para ver o final direto com um dublê, use `/orathion treino corte` com permissão de operador. Para incluir a disputa, use `/orathion treino ajuda:veterano,mana,terra,raio` e segure **Usar item** quando a barra aparecer.
- Confira também `/orathion treino ajuda:agua,gelo,natureza,ar` para comparar as outras magias. Esse grupo segue o desfecho sem veterano.
- Compare a opção de impacto ligada e desligada. Verifique se o efeito termina ao sair, se as magias não encobrem o gesto e se o FPS se mantém com quatro aliados. Use uma cópia descartável do modpack e confira os roteiros locais preservados na instalação.

## Orathion · Barreira sob o planeta em queda

O feixe abre um disco horizontal sob o planeta que cai. A borda permanece a 62 blocos acima da arena e o centro acompanha a superfície inferior do planeta com margem para o relevo. A malha, as magias dos aliados e os fragmentos usam o mesmo perfil. O reforço do veterano fica 2,6 blocos abaixo. Nenhuma dessas camadas envolve o mago ou o mundo ao fundo.

| Ticks | Ação e pose | Curva | Enquadramento e efeitos |
|---|---|---|---|
| 275–309 | Mago estende os braços e mantém a base | easeOutCubic e inOut | Abertura radial plana, plano geral a partir do 293 |
| 310–318 | Primeiro contato, braços em sustentação | inOut e easeOutCubic | Pausa de três ticks, pulso de FOV, som e anel de pressão |
| 319–337 | Carga chega ao quadril, cotovelos cedem | easeOutCubic | Plano de corpo inteiro, pausa de 332 a 335 |
| 338 | Disputa interativa com pés plantados | inOut e oscilação | No solo, plano lateral entre 54 e 91 ticks de disputa |
| 369–408 | Extensão e recuperação | inOut | Abertura no 373, retorno ao plano e dissipação |

Use `/amdiretor planeta 293` para comparar 309, 310, 318, 332, 373 e 390. O comando planeta percorre a linha principal sem parar no 338. Para ver a pressão progressiva use `/orathion treino planeta` e segure Usar item. Confira a volta à pose do jogador e a barra durante o plano lateral. Repita com `/orathion treino ajuda:veterano,terra` para verificar o reforço e os pilares. Em instalações com JSON editado, confira se o arquivo local contém o contato no tick 310 antes do teste.

## Etapa 6 · Disputa solo e exaustão

O roteiro mantém os 442 ticks e a sustentação no 338. Durante a disputa, o servidor continua decidindo vitória, derrota e consumo. Os pulsos extras são visuais e sonoros. A animação de entrada e a recuperação também se aplicam quando há aliados sem veterano. O desfecho do corte usa a cena própria.

| Ticks | Ação e pose | Curva | Câmera e efeitos |
|---|---|---|---|
| 259–275 | Transferir peso à esquerda, levantar o pé de trás no 265 e firmar no 268 | inOut e easeOutCubic | Três quartos. Feixe a partir do 275 |
| 329–335 | Ceder sob o planeta com ambos os pés firmes | easeOutCubic | Poeira nas duas solas, pausa de três ticks |
| Disputa a partir do 338 | Tranco nos quatro braços de Orathion, queda da barreira, recuo do peito e dos cotovelos | inOut | Primeiro pico no tick 30 da disputa. Repetir a cada 44 ticks. O perfil de 54 a 91 dá lugar ao rosto do mago de 92 a 131 |
| 364–372 | Subir o quadril até 366, abrir o peito até 368, disparar as palmas no 369 | inOut e easeOutCubic | Reduzir brilho e volume durante o preparo. Pausa de três ticks |
| 373–404 | Repelir o planeta enquanto os ombros descem | spring e easeOutCubic | Plano aberto até a saída do planeta |
| 405–442 | Apoiar o joelho direito e a mão no 416, respirar e levantar o olhar | easeOutCubic e inOut | Som de pedra, poeira e tremor. O branco começa no 432 |

1. Na cópia de teste, conferir se a cena instalada inclui a pose do tick 366 e a câmera do 405. Preservar roteiros locais personalizados.
2. Usar `/orathion treino planeta` e segurar Usar item. Soltar por um segundo e retomar. Conferir a queda da mão esquerda, a perda de luz daquele fluxo e as fissuras junto aos pés. A janela de graça inicial não deve simular perda de força.
3. Usar `/amdiretor planeta 364` para conferir a ordem da extensão e `/amdiretor planeta 405` para o apoio final. Confira a entrada real no treino interativo e use o ensaio abaixo para repetir a postura.
4. Conferir volume na cópia do modpack e comparar com o treino de aliados. A redução do ganho de reprodução não substitui a medição dos picos da mistura.

## Etapa 7 · Ensaio da disputa solo

O comando `/amdiretor disputa [tick]` mantém o roteiro do planeta na sustentação (338 no original) e controla os 180 ticks locais da disputa. Ele abre pausado em Criativo solo fechado, com o jogador em pé no chão. A entrada é simulada, sem custo de mana ou mensagens de controle do ritual. O perfil usa a mesma regra de pressão solo e a mesma suavização da pose do jogo. A partida real também depende dos comandos, da rede e do servidor.

| Tick local | Ação do mago | Pose e câmera | Efeitos |
|---|---|---|---|
| 0–53 | Sustentar | Pés plantados, pelve e peito cedem com curva inOut | Pulso no 30 |
| 54–91 | Resistir | Perfil mostra a barreira cedendo no centro | Pulso no 74 |
| 92–131 | Soltar no 96, retomar no 116 | Vista frontal, mão esquerda cai e a direita compensa. Retomada gradual | Perigo sobe e o pulso do 118 testa a recuperação |
| 132–180 | Recuperar a força | Retorno ao plano principal com respiração | Último pulso no 162 |

Comece em `/amdiretor disputa 95`. Marque **[**, use **Shift esquerdo + →** três vezes para chegar ao 118, marque **]** e ligue **O**. Use **Espaço** e **↓** para ver o trecho em câmera lenta. A faixa laranja indica o botão solto (96 a 115), os traços dourados indicam os pulsos e os azuis indicam as trocas de câmera ou de entrada. **G** e **Y** recalculam o esqueleto e os rastros ao recuar. **V** alterna os efeitos e a barra de ensaio. **N** permite comparar a câmera sem tremor. **R** e **B** usam o mesmo arquivo orathion_planeta.json do roteiro principal.

O som de cada pulso toca ao cruzar o tick com efeitos ligados. Buscar ou pausar não dispara sons. O ensaio termina na sustentação. Para ver a saída use `/amdiretor planeta 364`. Para testar o botão e a passagem contínua entre as cenas use `/orathion treino planeta`. Veja o [roteiro de gravação](prompt-claude-orathion-etapa-7.md).

## Etapa 8 · Fissuras e retomada do escudo

No Criativo solo fechado, em pé no chão, abra `/amdiretor disputa 95`. Aperte Espaço e acompanhe até o tick 140. Para repetir a recuperação inteira, marque **[** no 95 e **]** depois do 135. A marca 118 usada na etapa 7 corta a recuperação antes da onda verde. O ensaio usa os mesmos sinais de força, risco e apoio da barreira da luta. Só a entrada do ensaio tem o instante de soltura fixo.

| Tick local | O que conferir |
|---|---|
| 30, 74, 118 e 162 | Batida curta e onda azul que parte do contato e percorre a folha em 14 ticks. |
| 92–105 | Plano do rosto e braços. A mão esquerda cede após o 96. Primeiro estalo no 100. |
| 106–115 | Vista inferior da folha curva. Os caminhos âmbar se alongam até perto da borda. Segundo estalo no 110. |
| 116–131 | A mão recupera força. Após o pulso do 118, a resposta do escudo soa no 121 e uma onda verde sai do centro e firma as placas que restam. As que caíram não voltam. |
| 132–180 | Volta ao plano principal. A onda acaba no 135 e o mago termina de estabilizar a barreira. |

Compare **V** ligado e desligado, pause e volte quadro a quadro. Buscar um tick deve restaurar o desenho sem tocar um som. A prévia reproduz os ataques durante a reprodução e limita repetições rápidas do mesmo efeito. Os sons contínuos da arena pertencem ao treino. Use `/orathion treino planeta` para testar a resposta à entrada real. Repita segurando sem soltar e depois interrompa por um segundo fora dos ticks do ensaio.

Em `/orathion treino ajuda:veterano,mana,terra,raio`, confira o veterano parado, com as mãos nas costas, a ajuda dos outros e os cortes. Os pulsos periódicos são exclusivos do solo. Compare com e sem Angelica e registre o pico da saída sem normalizar. Confira também a passagem para o lançamento, a perda da disputa e o encerramento do som ao sair.

Os efeitos ward_fracture, ward_surge e ward_pulse vêm de gravações CC0, montadas por `tools/guardians/orathion_sounds.py`. Os três são Ogg Vorbis estéreo de 44,1 kHz. A primeira colisão mantém o áudio longo do planeta. A disputa não o empilha a cada pulso. A lógica de mana, o dano e os tempos do servidor permanecem iguais.

## Etapa 9 · Esforço do mago no solo

Há dois relógios. Em `/amdiretor disputa`, o tempo local começa quando o roteiro para no tick 338. Em `/amdiretor planeta`, o tempo é o do roteiro de 442 ticks. A disputa real dura de acordo com a entrada aceita pelo servidor.

| Como conferir | O que observar |
|---|---|
| `/amdiretor disputa 25` | Reproduza até o pulso no 30. Os joelhos cedem e os antebraços vibram em ritmos diferentes. Compare com o pulso no 162. |
| `/amdiretor disputa 92` | Até o 105 a câmera acompanha o rosto. Ao soltar no 96 a mão esquerda perde altura. No 106 a câmera volta a mostrar a folha por baixo. |
| `/amdiretor disputa 140` | Veja as doze lascas próximas aos pés e a mana que escapa pelos braços. O pulso seguinte ocorre no 162. Pause e recue para comparar a mesma pose. |
| `/amdiretor planeta 356` | Compare a base no 364, a onda junto ao chão no 366, os cotovelos no 367 e a descarga no 369. A pose permanece firme até 372 e o plano muda no 373. |

Use **G** para conferir as solas e **V** para isolar o corpo. Com **N**, compare o enquadramento sem tremor. O volume da sustentação baixa brevemente antes das batidas na partida. Para ouvir essa camada, entre em `/orathion treino planeta`. O ensaio local toca os ataques isolados. A redução de volume se aplica ao escudo, preservando o ambiente e os outros sons do jogo.

Teste uma vez sem soltar e outra soltando por um segundo após a primeira batida. A postura e os efeitos devem acompanhar a força real em ambas. Compare com `/orathion treino ajuda:veterano,mana,terra,raio`. Os acréscimos de esforço e o golpe sonoro final são exclusivos do solo. Os fragmentos são desenhos temporários. A arena, a mana e os tempos da luta continuam sob controle do servidor.

## Etapa 10 · Fragmentação do planeta

No Criativo solo sem LAN, use o diretor para pausar, avançar e voltar pelos mesmos quadros. A posição das lascas acompanha o tick da cena. O teste pressupõe os roteiros originais de Orathion e o planeta de blocos carregado.

| Ensaio | O que observar |
|---|---|
| `/amdiretor corte 184` | No 185, as primeiras lascas saem do ponto de contato. Até o 197, as duas frentes percorrem a crosta. Nenhuma lasca deve aparecer à frente da onda. |
| `/amdiretor corte 199` | Entre 199 e 202, a abertura das metades fica em dez blocos. As placas continuam girando. Confira os rastros junto ao miolo e o deslizamento na barreira. |
| `/amdiretor corte 212` | As placas perdem o brilho e diminuem. No 226 o quadro está livre dos fragmentos, antes do retorno à arena no 227. |
| `/amdiretor planeta 369` | Depois do empurrão, no plano aberto de 373 a 404, uma faixa da crosta se solta por baixo. O planeta continua inteiro. O retorno ao mago no 405 deve estar limpo. |

Repita com `/orathion treino planeta` e `/orathion treino ajuda:veterano,mana,terra,raio`. Compare o ramo solo e o corte do veterano em 4:3 e 16:9. Confira na placa de vídeo com e sem Angelica se o lado distante fica oculto pelo planeta e se o céu e as texturas voltam ao normal. As peças existem apenas no desenho do cliente. Nenhum bloco da arena deve cair, gerar itens ou causar dano.

## Etapa 11 · Os dois finais de Orathion

A cena `morte` mostra a vitória do mago e dura 430 ticks. A cena `derrota` dura 190 ticks. Os dois roteiros mantêm os sons e as falas nos ticks originais. O livro em cena é um ator visual. O roteiro não entrega um item nem altera a progressão.

| Ensaio | O que observar |
|---|---|
| `/amdiretor morte 0` | O mago começa curvado na posição final do solo. Os pés ficam no chão enquanto ele levanta o tronco. Orathion tenta resistir no 52 e perde a postura. |
| `/amdiretor morte 123` | Confira a chegada dos feixes e a luz dos mundos nos ticks 144, 160, 176, 192 e 208. Cada mundo tem um pulso e um som. |
| `/amdiretor morte 237` | O livro e o brilho descem juntos. O som marca a chegada à palma direita no 247. A pose se mantém até 250, o cotovelo cede até 253 e o braço volta a subir. O livro com meta 1 usa apenas o movimento do roteiro. |
| `/amdiretor morte 319` | A voz começa no 326. A frase aparece no 328 e o mago ergue o olhar. No 350, o plano abre para o céu. |
| `/amdiretor derrota 0` | A palma esquerda baixa primeiro. A direita sustenta o feixe. A barreira estala no 18 e desaparece até o 36. |
| `/amdiretor derrota 36` | Compare 43, 44 e 47. O contato usa a margem de 13 blocos do relevo da barreira. O escurecimento começa no 48 e a frase de Orathion aparece no 90. |

No Criativo solo sem LAN, use **G** para conferir as solas e **N** para comparar sem tremor. Volte de 253 a 246 e avance de novo para verificar o contato. Reproduza com os efeitos ligados em 4:3 e 16:9. Para conferir som, entrada e saída, use `/orathion treino morte` e `/orathion treino derrota` numa instância de testes. Repita após o solo e após o corte com veterano. Verifique a restauração de câmera, corpo e controles nos dois clientes.

Se a instalação usa cenas editadas, compare os arquivos locais em `config/amcinematics/scenes` com os recursos do JAR. O carregador preserva versões personalizadas. Confira a existência das novas chaves do livro no 247 e da colisão no 44.

## Etapa 12 · Atuação de Orathion

Na luta, os quatro braços recebem uma camada de movimento nos cotovelos e nos dedos. O ombro acompanha a rotação do peito. A mão dianteira direita lidera o punho e a esquerda lidera o gesto de apontar. O segundo braço entra quatro ticks depois, seguido pelos traseiros nos ticks 7 e 10. A ordem se inverte entre os lados ao apontar. Os alvos do combate permanecem nos pontos calculados pelo servidor.

| Ensaio | O que observar |
|---|---|
| `/amdiretor chegada 377` | Orathion vira o rosto para a câmera no 387, sustenta o olhar até o 390 e baixa a cabeça na direção do mago entre 451 e 471. |
| `/amdiretor planeta 97` | Compare a preparação, a puxada no 108 e a recuperação. No 310, os braços absorvem o choque da barreira. No 401, observe a reação ao retorno do planeta. |
| `/amdiretor corte 34` | A carga muda gradualmente até o plano do 45. Veja o contrapeso dos braços de trás na puxada do 66. Repita no 199 e no 278 para conferir o corte e a perda de força. |
| `/amdiretor morte 50` | O peito recua com o som no 52. A partir do 124, os feixes de devolução saem da luz no peito enquanto o tronco desaba. |
| `/amdiretor derrota 16` | A ruptura e o impacto voltam a carregar os braços nos ticks 18 e 44. |
| `/orathion treino luta` | Compare as fases, a mão que aponta e o punho. Ao acertar o chefe, confira recuo e recuperação sem mudar a área dos avisos. Compare com vários ataques consecutivos. |

A reação começa quando o cliente observa perda de vida na mesma fase. O pico vai do segundo ao quinto tick, com recuperação até o 16º. Há um intervalo de oito ticks entre inícios de reação. Cura, entrada em cena e troca de fase não disparam o recuo. Perdas de vida por queda de Guardiões também podem aparecer como reação. Atrasos de rede podem alterar o instante percebido por cada jogador.

Conferir em velocidade normal, em câmera lenta e voltando a um mesmo tick. Comparar o enquadramento com e sem tremor e revisar as palmas com os feixes visíveis. Em dois clientes, observar o mesmo golpe, os avisos do chão, o olhar e o alvo do peito. Cenas personalizadas já instaladas podem preservar as chaves antigas de chegada e corte.

## Etapa 13 · Ataques na arena

Use `/orathion treino luta` com permissão de operador numa instalação de teste. Durante a luta, use um comando da tabela por vez. Para testar o agarrão e o dano, o alvo deve estar vulnerável. Os tempos contam desde o primeiro aviso de cada ataque a 20 ticks por segundo. A rede pode atrasar a imagem. A câmera continua livre.

| Comando | Ataque e ticks | O que observar |
|---|---|---|
| `/orathion ataque 0` | Punho, 0–32 | A borda fixa tem 11 blocos de raio. O anel interno encolhe, o punho fecha e o pulso chega a 15,5 blocos acima do disco no 32. A pose fica firme até o 35. O impacto gera a onda que se deve pular. Na terceira fase, os demais impactos ocorrem no 58 e no 84. |
| `/orathion ataque 10` | Tornado, 30–300 | Mire no olho móvel. Cada acerto válido preenche um segmento dourado. Um olho pede seis acertos. Quando há três, cada um pede três e tem seu próprio marcador. |
| `/orathion ataque 11` | Fim do Mundo, 0–36 por faixa | As setas sugerem sair pelos dois lados, mantendo a linha central branca. Em cruzamentos, confira as duas áreas antes de escolher o caminho. A faixa tem 2,6 blocos de cada lado. |
| `/orathion ataque 12` | Arsenal, 0–332 | As oito setas verdes apontam para dentro do abrigo de raio 7. Os pulsos acompanham as oito rajadas entre 178 e 248, a cada dez ticks, e a espada gigante no 312. |
| `/orathion ataque 13` | Mão do Colosso, 0–154 no solo ou 0–152 em grupo, sem atraso | O desenho dos dedos segue o alvo até o 50. A marca fixa dura 34 ticks no solo ou 32 em grupo. A perseguição pode durar até 60 ticks extras se a saída estiver bloqueada. Se capturado, o jogador pode receber ajuda ou acertar a mão por dentro. Confira a abertura após cinco acertos válidos, fuga ou fim do prazo. |
| `/orathion ataque 14` | Passagem Arcana, 0–60 | A fenda acompanha o alvo até o 44. O pulso sobe nos seis ticks anteriores ao impacto, alcança o plano da arena no 60 e permanece ali até o 63. Na fase três, confira também 100 e 140. |
| `/orathion ataque 20` | Ponto Final, 30–260 | Sobre a esfera há cinco segmentos. Cada elemento novo enche um segmento. Repetir preenche um quarto. Teste uma sequência mista e outra sem completar a tempo. |

O servidor informa a meta e o progresso em quartos pelo campo inteiro 20 do DataWatcher da entidade de cada alvo. Use a mesma versão nos dois lados. O relógio dos avisos de chão, da fenda, da esfera e do abrigo segue os ticks do cliente e a fração de renderização. O servidor continua determinando dano, área, recarga e sucesso. Os indicadores mostram confirmações recebidas e não preveem os acertos.

Compare em dois clientes com entrada tardia, pausa em mundo solo e troca de dimensão. Teste com partículas no mínimo e com e sem Angelica. Confira o contraste em primeira pessoa, os avisos simultâneos e a remoção das marcas ao terminar. A prévia `treino ajuda:veterano,mana,terra,raio` percorre o final cinematográfico e não demonstra estes ataques.

## Etapa 14 · Alertas e impactos de Orathion

Na chegada, confira o olhar silencioso. O jogo ignora a antiga frase de abertura também em cópias locais do roteiro original. As legendas reconhecidas acompanham o idioma do cliente e os textos personalizados continuam intactos. A dublagem experimental ficou fora desta compilação.

Use `/orathion treino luta` e confira o símbolo de cada magia com `/orathion ataque 10` a `14` e `20`. Os efeitos de conjuração começam nos ticks 5, 35, 14, 12, 33 e 3 após o anúncio. O punho acende faíscas no contato. Observe o som de confirmação ao atingir o Tornado, a Mão e o Ponto Final. Compare os níveis de partículas e teste a troca de dimensão.

## Sons e trilha das cenas

Um evento `sound` aceita `volume`, de 0,05 a 1. Sem ele, os sons do Orathion tocam no volume cheio, ou a cerca de um terço em `orathion_planeta`, e os outros a um quarto. Os sons `orathion.scene.*` têm a duração do plano em que tocam: o comentário de cada um em `tools/guardians/orathion_scene_sounds.py` diz em que segundo cai cada golpe, então mude os dois juntos.

A lista `score` diz qual música vale a partir de cada tick. O piano tem compassos de 80 ticks e a peça da chegada, de 96. `tools/guardians/orathion_music.py` diz em que tick cai cada compasso. Se uma cena mudar de tamanho, corte a música de novo.

## Luta automática

Consulte a [seleção de ataques](orathion-etapa-15.md), a [coordenação dos Guardiões](orathion-etapa-16.md) e as [rotas de esquiva e janelas de contra-ataque](orathion-etapa-17.md).
