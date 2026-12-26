# Revisão antiestática

- [ ] Ler chaves herdadas. Conferir transições lineares inclusive câmera sem ease e gestos isolados.
- [ ] Revisar poses com mais de oito ticks e diferenciar tensão, impacto e paralisia acidental.
- [ ] Ver contato dos pés, mãos, direção do olhar, base assimétrica e arco das extremidades.
- [ ] Ver uma vez em velocidade normal, outra em 0,25× e avançar tick a tick em torno do contato.
- [ ] Desativar efeitos, observar silhueta e só então restaurar cada camada. Confirmar impacto, FOV e leitura dos avisos.
- [ ] Conferir a mesma pose com câmera fixa e roteirizada. Comparar revisões no mesmo tick.
- [ ] Validar pelo parser do mod, reabrir a cena e testar saída e falha. Conferir cliente e servidor quando aplicável.

Se o Modo Diretor estiver disponível, usar /amdiretor planeta 332 ou /amdiretor chegada 104 no Criativo solo. Usar /orathion treino para o fluxo interativo. Sem runtime, registrar a pendência visual e os ticks para reprodução.

Na etapa 3, conferir /amdiretor impulso 14 com G e Y. Alvo verde indica erro até 0,01 bloco. Vermelho indica erro maior. A marca só aparece com apoio praticamente total. Conferir o punho do tick 14 ao 17 e o retorno até 36. Testar busca para trás para detectar inércia dependente da ordem de renderização.
