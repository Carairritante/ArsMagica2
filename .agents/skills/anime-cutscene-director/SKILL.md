---
name: anime-cutscene-director
description: Dirigir, programar e revisar cutscenes, lutas, magia e atuação corporal estilo anime em Minecraft, especialmente AM2 New Era, AMCinematics e Orathion. Usar para avaliar vídeos, tirar rigidez de poses, planejar cenas em ticks, calibrar o rig e sincronizar câmera, impacto e efeitos.
---

# Direção de animação do AM2

Responder em português do Brasil por padrão. Identificar primeiro quem conduz a ação, a força que recebe e a reação que o público precisa enxergar. Preservar o visual quadrado, a leitura em silhueta e o poder dos chefes. Respeitar o escopo solicitado. Em análises de vídeo, separar tempo observado, tick do roteiro e hipótese. Não editar o jogo se o pedido for apenas avaliação.

## 1. Inspecionar

Ler AGENTS.md do projeto e [calibração](references/rig-calibration.md). Conferir a revisão, a cena e seu consumidor no código. Registrar eixos, pivôs, unidades, TPS, interpolação parcial, ponto de apoio, espaço local e autoridade de rede. Distinguir pose do jogador, ator, segunda faixa e braço do gigante. Não presumir ossos, IK, hierarquias ou curvas novas.

## 2. Dirigir antes de programar

Entregar primeiro a tabela com intervalos inclusivos, mesmo em ajustes pequenos. Identificar o tick exato do contato, o ponto fixo e qual parte continua por inércia. Em cenas existentes, preservar os tempos de rede e as pausas interativas. Propor alterações de duração separadamente.

| Intervalo (ticks) | Personagem | Ação | Pose (root + tronco + membros) | Easing | Câmera e VFX |
|---|---|---|---|---|---|
| início–fim | quem | intenção e força | apoio, quadril, peito, extremidades | por faixa | enquadramento, som, gatilhos |

Consultar [chegada](examples/orathion-arrival.md) e [planeta](examples/orathion-planet.md) para modelos de aplicação. Escolher a linguagem de [atuação](references/character-acting.md), [elementos](references/elemental-movement.md), [combate](references/combat-choreography.md) ou [gigantes](references/giant-boss-animation.md).

## 3. Construir poses e camadas

- Começar pelo apoio e pela pelve, compensar no peito e só então conduzir cabeça e membros. Proibir golpes com braço isolado. Sob força externa, identificar o contato e transferir a carga para a base. Ver [mecânica](references/body-mechanics.md).
- Usar [presets](references/pose-library.md) nomeados na autoria. Gerar valores compatíveis com o leitor real. Evitar campos fictícios. Compor base, esforço, respiração, reação e correção de contato nessa ordem. Evitar espelhamento exato.
- Exigir antecipação com tensão, disparo curto, ultrapassagem e assentamento. Proibir transições lineares em ações autoradas. Declarar a curva de chegada por faixa como em [ritmo](references/easing-and-timing.md).
- Em sustentações além de 8–10 ticks, incluir respiração, carga progressiva ou reação. Preservar pausas dramáticas curtas. Variar fase entre membros e entre personagens.
- Marcar todo impacto com 3–5 ticks de hitstop visual, pulso de FOV, shake, poeira ou partículas e som. Graduar intensidade. Respeitar redução de efeitos e [sincronia](references/multiplayer-sync.md). Conferir [câmera](references/camera-direction.md) e [gatilhos](references/camera-vfx-hooks.md).
- Trabalhar dentro do [orçamento de desempenho](references/performance.md). Preservar asas, escudo, progressão, dano e cenário permanente fora de pedidos explícitos.

## 4. Revisar

Rodar `python3 <pasta-da-skill>/scripts/audit_scene.py <cena.json>` para triagem e aplicar a [revisão visual](references/quality-checklist.md). Corrigir trechos lineares, braços sem compensação, pés deslizando, poses mortas, colisões escondidas e avisos obstruídos. Reproduzir sem efeitos e restaurá-los por camada. Registrar cada pendência com arquivo e tick. Distinguir análise estática, testes, compilação e execução observada no jogo.
