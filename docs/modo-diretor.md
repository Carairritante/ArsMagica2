# Modo Diretor do AM2

Use uma cópia de teste, de preferência em terreno plano e livre. No **Criativo em mundo solo fechado**, fique no chão e abra o chat. O comando é registrado no cliente. A câmera começa pausada e o jogador continua no lugar. A simulação do mundo pode continuar.

| Comando | O que abre |
|---|---|
| `/amdiretor lista` | Cenas disponíveis em config/amcinematics/scenes |
| `/amdiretor chegada 104` | Pouso na arena |
| `/amdiretor planeta 332` | Compressão máxima na cena do planeta |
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
4. Em outro treino, use `/orathion treino ajuda:mana,terra`. Segure **Usar item** durante a disputa. Confira o fluxo entre as palmas e a volta da câmera ao mago. O papel veterano leva a outro desfecho, por isso foi omitido aqui.
