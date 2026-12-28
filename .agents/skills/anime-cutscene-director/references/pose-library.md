# Biblioteca de autoria

Ângulos em graus. Cada linha é uma pose completa com w=1 e move=[0,0,0]. D e E são do personagem. As duas primeiras vêm de orathion_planeta, ticks 332 e 338. As demais são pontos de partida a testar. Não escrever os nomes como propriedades JSON.

| Pose | waist / head | Braço D | Braço E | Perna D | Perna E |
|---|---|---|---|---|---|
| HOLD_HEAVY_IMPACT | 52 / −30 | −156,0,20,−88 | −156,0,−20,−88 | −88,8,90 | 10,5,80 |
| HOLD_HEAVY_PRESSURE | 32 / −44 | −144,0,16,−64 | −144,0,−16,−64 | −56,8,78 | 22,6,44 |
| HAND_STRIKE_WINDUP | 17 / −4 | 24,−12,26,−85 | −62,14,−20,−42 | −12,10,34 | −35,6,40 |
| HAND_STRIKE_IMPACT | 26 / −8 | −108,−4,12,−8 | 22,18,−22,−56 | 16,8,12 | −52,9,60 |
| HERO_LANDING | 62 / 18 | −65,4,8,−12 | 30,8,−45,−22 | −78,8,92 | 5,10,84 |
| EXPLOSION_RECOIL | −16 / 14 | −92,−30,24,−76 | −68,18,−26,−88 | −36,12,40 | 12,10,28 |

Para variar HOLD_HEAVY_PRESSURE, adicionar 6° de flexão em um joelho e atrasar a recuperação do cotovelo oposto 2 ticks. Conferir contato das palmas. Não somar offsets cumulativos a cada frame. Reamostrar a pose base e limitar o resultado.
