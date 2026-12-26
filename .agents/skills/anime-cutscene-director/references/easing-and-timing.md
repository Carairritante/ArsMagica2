# Ritmo a 20 TPS

Um tick vale 50 ms nominais. Usar u limitado a [0,1] no segmento. A chave de destino seleciona a curva. No leitor atual, câmera admite in (u²), out (u·(2−u)), inOut (u²·(3−2u)) e linear por padrão. Pose e ator distinguem apenas linear de inOut, com inOut implícito. Usar inOut explícito para poses e atores. Cut separa planos.

| Fase | Ticks de partida | Gesto |
|---|---|---|
| Antecipação | 6–12 | carregar peso |
| Tensão | 2–3 | segurar intenção |
| Snap | 2–4 | cruzar distância |
| Hitstop | 3–5 | repetir pose no fim do intervalo |
| Overshoot | 2–3 | exceder o alvo com limite |
| Recuperação | 6–14 | estabilizar base e depois membros |

Curvas de autoria para amostrar antes de exportar, sem enviar seus nomes ao parser atual.

- easeInExpo(u) = 0 em 0, senão 2^(10u−10).
- easeOutBack(u) = 1 + 2,70158·(u−1)³ + 1,70158·(u−1)².
- easeInOutQuint(u) = 16u⁵ abaixo de 0,5, senão 1−(2−2u)⁵/2.

Traduzir extremos e inflexões em poucas chaves inOut. Conferir velocidades intermediárias, pois cada chave suavizada freia. Não alegar reprodução exata da curva. Não ultrapassar o chão ou um contato fixo.
