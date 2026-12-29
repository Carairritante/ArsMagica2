# Vestes de Mago

O material MAGE seleciona o modelo de cada peça em AMArmor. O capuz preserva o rosto do jogador. As mangas acompanham os braços e a capa acompanha a passada. As gemas usam a afinidade disponível no cliente ou turquesa quando ela falta. A linha dos bordados acompanha CastingAnimationState. Nenhuma alteração de estatísticas, receitas, NBT, pacotes de rede ou versão do mod.

O inventário e o NEI usam addInformation. O percentual por peça vem da tabela de redução nominal do Forge. A ordem do inventário começa nos pés. A descrição informa quantas peças estão equipadas, ou o requisito de quatro peças se o jogador não estiver disponível. Shift continua mostrando os detalhes de infusão. Manter pt_BR e en_US alinhados aos multiplicadores das seguintes rotinas.

- SpellHelper.attackTargetSpecial aplica 1,05 ao dano de magias elegíveis.
- SpellUtils.modifyDurationBasedOnArmor aplica 1,25 à duração dos efeitos compatíveis.
- ExtendedProperties.manaBurnoutTick multiplica o tempo de regeneração por 0,80.
- ArmorHelper.HandleArmorInfusion multiplica o custo de reparo com mana por 0,75.

## Verificação

Execute `bash tools/armor/mage/check.sh` com Python 3 e um JDK que aceite fonte e destino Java 8. Os testes usam substitutos de Minecraft, Forge e OpenGL e exercitam os modelos, as camadas de brilho, a restauração da luz, as combinações de peças e os textos nos dois idiomas.

No cliente, confira o rosto, a capa, a corrida, o agachamento e a conjuração em terceira pessoa. Teste as descrições no NEI e no inventário, com e sem Shift, trocando entre 3 e 4 peças. Verifique com outro jogador e, em cópia descartável do pack, com Futura3D. Renderizadores externos podem substituir as camadas de armadura do Forge.
