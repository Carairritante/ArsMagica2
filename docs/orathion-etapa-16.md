# Orathion · Cooperação dos Guardiões

Os dez Guardiões invocados continuam usando as próprias magias e animações. O servidor coordena quem recebe a próxima investida e quando ela começa. A mudança vale apenas para os Guardiões criados por Orathion. Os Guardiões encontrados em seus rituais comuns conservam a escolha de alvos e os intervalos originais.

## Como funciona

- Cada Guardião livre prefere o jogador em pé com menos Guardiões atribuídos. Em empate, prefere alguém próximo e mantém a mira se a diferença para a melhor opção for de até cinco blocos.
- A distribuição é revista a cada 20 ticks e quando há uma baixa ou um Guardião livre sem alvo. Um golpe iniciado conserva a direção prevista pelas regras da magia. Se alguém cair ou sair, deixa de ser escolhido para novos golpes.
- No máximo dois Guardiões podem iniciar ou manter ações ofensivas diretas do grupo contra a mesma pessoa. Os outros ainda se movem e podem se preparar para o turno seguinte.
- Os intervalos abaixo são mínimos medidos entre inícios. A distância até o alvo, a duração do golpe e a recuperação própria de cada Guardião também influenciam o ritmo.

| Situação | Intervalo mínimo |
|---|---:|
| Dois inícios na mesma arena, mesmo com alvos diferentes | 5 ticks |
| Mesmo alvo após golpe comum, até quatro Guardiões | 16 ticks |
| Mesmo alvo após golpe comum, cinco ou mais Guardiões | 12 ticks |
| Mesmo alvo após uma ação de grande área | 24 ticks |
| Entre duas ações de grande área | 60 ticks e término da anterior |

O grupo de grande área abrange as ações internas `DOMAIN`, `JUDGEMENT` e `ROCK_RAIN`. Um efeito persistente ou projétil pode sobreviver à ação de origem. O limite de dois regula o início de golpes dirigidos ao jogador. Explosões vizinhas, criaturas secundárias, golpes de Orathion e eventos de entrada ou transformação ainda podem alcançar a mesma região.

## Ensaio no Minecraft

Em cópia de teste, use `/orathion treino luta`. Deixe as ondas acontecerem naturalmente e grave a última convocação. Compare com a mesma luta antes da etapa 16.

1. Solo, observe se os Guardiões alternam os avisos e ainda se aproximam quando aguardam. Verifique se existe espaço para responder após cada golpe longo.
2. Com dois jogadores, comece junto e depois ocupe lados opostos. Observe as miras quando os dois se cruzam e compare com os alvos das magias já anunciadas.
3. Faça um participante cair, ajude-o e repita com desconexão. Confira se os próximos golpes diretos só procuram quem ainda está na arena e em pé.
4. Na chamada dos dez, observe a mistura de ataques de área. Anote o tick, as duas ações e a rota de saída disponível quando houver sobreposição.
5. Confira a transição de fase, a vitória após a queda dos Guardiões e a saída antecipada. Teste também um Guardião do ritual comum fora da dimensão de Orathion.

## Proposta para a etapa 17

Coordenar os golpes do próprio Orathion com os perigos que permanecem no piso. Primeiro testar o abrigo do Arsenal durante uma chuva de pedras e a rota de fuga da Mão do Colosso durante uma área persistente. Se uma combinação bloquear todas as saídas, adiar a segunda ameaça antes de anunciá-la. Preservar o destino de cada aviso já visível e medir a margem de fuga no solo e em dupla. Esta proposta ainda não está implementada.
