# Ritmo a 20 TPS

Um tick vale 50 ms nominais. Usar u limitado a [0,1] no segmento. A chave de destino seleciona a curva. Na base antiga, câmera admite in (u²), out (u·(2−u)), inOut (u²·(3−2u)) e linear por padrão. Pose e ator distinguem apenas linear de inOut, com inOut implícito. Manter essa semântica para nomes antigos. Cut separa planos.

| Fase | Ticks de partida | Gesto |
|---|---|---|
| Antecipação | 6–12 | carregar peso |
| Tensão | 2–3 | segurar intenção |
| Snap | 2–4 | cruzar distância |
| Hitstop | 3–5 | repetir pose no fim do intervalo |
| Overshoot | 2–3 | exceder o alvo com limite |
| Recuperação | 6–14 | estabilizar base e depois membros |

## Etapa 3

Conferir primeiro se Scene.Ease inclui BEZIER. Se incluir, usar os nomes diretamente em ease nas faixas camera, pose, second e nas chaves de atores.

- easeInExpo para acelerar até o contato. easeOutExpo e easeOutCubic para dissipar.
- easeInOutQuint para preparação longa e mudanças de direção.
- easeOutBack para ultrapassagem única e spring para oscilação amortecida. Reservar espaço para a extrapolação. Testar enquadramento e contato nos instantes intermediários.
- bezier com o campo adicional bezier=[x1,y1,x2,y2], quatro números de 0 a 1. Testar [0.4,0,0.2,1] para entrada gradual e saída rápida.

Em pose e second, usar delay de 0 a 0,75 como fração do intervalo antes de iniciar os braços. Peito e cabeça esperam metade desse atraso. A base começa primeiro. O contato chega no tick marcado. Usar inertia de 0 a 1 para o movimento residual do tronco e dos braços durante os oito ticks seguintes. Deixar livre a janela de pausa. As duas opções valem apenas para a chave em que aparecem.

Na revisão antiga, usar inOut e distribuir manualmente os extremos em poucas chaves. Não emitir nomes que o parser desconhece.
