# Modo Diretor do AM2

Use uma cópia de teste, de preferência em terreno plano e livre. No **Criativo em mundo solo fechado**, fique no chão e abra o chat. O comando é registrado no cliente. A câmera começa pausada e o jogador continua no lugar. A simulação do mundo pode continuar.

| Comando | O que abre |
|---|---|
| `/amdiretor lista` | Cenas disponíveis em config/amcinematics/scenes |
| `/amdiretor chegada 104` | Pouso na arena |
| `/amdiretor planeta 332` | Compressão máxima na cena original |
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
