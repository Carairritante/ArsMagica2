#!/usr/bin/env python3
"""The Arcane Guardian's sounds: bells, glass, the pages of his book and whispers. How, and what it needs: recorded.py.
The Winter and Air Guardians use some of them too."""
from recorded import S, air, chord, main, sound, sub

G, M = 'guardian/arcane/', 'mob/arcaneguardian/'

sound(G + 'beam', [
    S('laser/beam', -9, 0, 0, dur=2.9, fade_in=.05, fade_out=.3), S('rocket/launch', 2, -1, 0, cut=[.6, 4.0], fade_in=.1, fade_out=.4), S('explosion/near', -4, -1, 0), S('thunder/crack', 1, -4, 0, seed=1, cut=[.12, 2.4], fade_out=1.2), S('hose/spray', 2, -8, .05, cut=[.3, 3.5], fade_out=.4),
    *chord('note/church_bell', (-5, 2), -7, 0, 0, cut=[0, 3.4], fade_out=1.5), S('wind/window', 5, -6, 0, cut=[1.1, 5], fade_out=.6), sub(85, 40, 2.8, -5, decay=2.6)],
      lufs=-7, seconds=3.8, space='hall')
sound(G + 'burst', *[[
    S('explosion/near', -2 - s, 0, 0), S('glass/break', -3, -3, .02, seed=s), S('note/hand_bell', -5 + 5 * s, -7, 0, cut=[0, 1.5], fade_out=1.2), S('magic/cast', 0, -5, 0, cut=[.35, 1.1]), S('thunder/crack', 2, -5, 0, seed=1, cut=[.12, 1.2], fade_out=.8), sub(110, 38, .6, -4)] for s in (0, 1)],
    lufs=-8, seconds=1.8)
# a glass wall that stands and hums
sound(G + 'counter', [
    S('note/wine_glass', -7, 0, 0, fade_out=1), S('note/wine_glass', 0, -4, .08, fade_out=1), S('note/singing_bowl', 3, -3, 0, cut=[0, 3.4], fade_in=.3, fade_out=1), S('sword/draw', -3, -3, 0, cut=[.05, 1.1], fade_out=.4), S('pad/glass', 3, -6, .1, fade_out=.8), S('shine/sweep', -5, -7, 0), S('gasp/breath', -7, -9, .1)],
      lufs=-10.5, seconds=3.6, space='hall')
# in for an instant, and out at .1 s: it strikes at once
sound(G + 'countered', [
    S('suck/in', 4, -4, cut=[.35, .6], ends=.1), S('glass/break', -4, 0, .1), S('clash/sword', -5, -1, .1), S('explosion/near', -2, 0, .1), S('note/church_bell', 0, -5, .1, cut=[0, 2], fade_out=1.6), S('note/crotales', -12, -11, .1, cut=[0, 1.6], fade_out=1.4), S('gasp/breath', -7, -6, .25), sub(110, 35, .7, -3, .1)],
      lufs=-8, seconds=2.3, space='hall')
# also the Winter Guardian's stagger
sound(G + 'crack', *[[
    S('glass/break', -5 - s, 0, 0, seed=s), S('ice/crack', -3, -1, 0, seed=s, cut=[.0, .8], fade_out=.2), S('break/glass', -1, -4, .04), S('hit/metal', -5, -6, 0), sub(130, 55, .3, -6)] for s in (0, 1)],
    lufs=-9, seconds=1.2)
# the edge of a page first, the weight .05 s after it
sound(G + 'cut', *[[
    S('sword/swing', 0, 0, 0, seed=s), S('swish/zing', -4 - s, -1, 0), S('paper/rip', -5, -3, .03, fade_out=.2), S('explosion/near', -3, -1, .05), S('glass/break', -2, -5, .06, seed=s), S('note/crotales', -9 - 2 * s, -11, 0, cut=[0, 2], fade_out=1.7), S('whoosh/pass', 2, -5, 0, cut=[.4, 1.4]), sub(100, 34, .7, -3, .05)] for s in (0, 1)],
    lufs=-8, seconds=2.4, space='hall')
sound(G + 'domain', [
    S('explosion/huge', -4, 0, 0, cut=[0, 3], fade_out=1.8), S('note/church_bell', -12, 0, 0, cut=[0, 2.6], fade_out=1.6), S('note/church_bell', -5, -4, .45, cut=[0, 3.4], fade_out=2), S('note/tubular_bell', -10, -8, .9, cut=[0, 2.6], fade_out=2), S('page/turn', -4, -4, .1, events=dict(count=7, gap=.4, loose=.5)), S('gasp/breath', -9, -6, 1.0, events=dict(count=4, gap=.8, loose=.5)),
    S('swell/gong', -5, -6, .2, cut=[1, 4.6], fade_in=.8, fade_out=2), S('wind/window', -2, -6, .2, cut=[1, 5], fade_in=.5, fade_out=2), sub(70, 28, 2, -3)],
      lufs=-7.5, seconds=5.6, space='cathedral')
sound(G + 'drank', [
    S('impact/suck', -2, -1, 0, cut=[0, .45]), S('rise/breath', 5, -2, 0, cut=[.2, 1.5]), S('magic/cast', -5, -1, .45, fade_out=.5), S('note/hand_bell', 0, -9, .5, cut=[0, 1.4], fade_out=1), S('page/turn', -3, -4, 0, seed=1), S('bubble/rise', -5, -5, .6)],
      lufs=-10, seconds=2.0)
# it swells until 2.4 s and stops; also the Winter and Air Guardians'
sound(G + 'gather', [
    S('rise/breath', -2, 0, cut=[0, 1.5], ends=2.4), S('note/church_bell', 0, -2, reverse=True, cut=[0, 2.2], fade_in=1.6, ends=2.4), S('note/wine_glass', 0, -6, reverse=True, cut=[0, 2.0], fade_in=1.4, ends=2.4), S('riser/tension', 0, -9, cut=[.4, 2.8], ends=2.4), S('page/turn', -2, -5, .2, events=dict(count=6, gap=.5, faster=.85, softer=1)), S('thunder/crack', -2, -4, reverse=True, cut=[.2, 1.4], fade_in=1, ends=2.4)],
      lufs=-9, seconds=2.45, space='hall', fade=.05)
# the same, shorter: it stops at 1.65 s
sound(G + 'surge', [
    S('rise/breath', 1, 0, cut=[0, 1.5], ends=1.65), S('note/church_bell', -5, -2, reverse=True, cut=[0, 1.6], fade_in=1.1, ends=1.65), S('note/wine_glass', 3, -7, reverse=True, cut=[0, 1.4], fade_in=1, ends=1.65), S('riser/tension', 3, -9, cut=[1.0, 2.8], ends=1.65), S('page/turn', -1, -4, .05, events=dict(count=6, gap=.36, faster=.82, softer=1)), S('thunder/crack', -4, -3, reverse=True, cut=[.2, 1.3], fade_in=.9, ends=1.65)],
      lufs=-9, seconds=1.7, space='hall', fade=.05)
sound(G + 'hit', *[[
    S('explosion/small', -3, -2, 0, seed=s), S('glass/break', 0 - s, 0, 0, seed=s), S('note/hand_bell', -s * 2, -8, 0, cut=[0, .8], fade_out=.6), S('punch/body', -3, -2, 0, seed=s), S('sparkle/burst', -7, -10, 0)] for s in (0, 1, 2)],
    lufs=-11, seconds=1.0)
sound(G + 'lance', *[[
    S('bow/shot', -3, -2, 0), S('whoosh_fast/whip', -s, 0, 0), S('swish/zing', -1, -2, .02), S('note/crotales', -12 + s, -12, 0, cut=[0, 1], fade_out=.8), S('laser/pulse', -7, -8, 0), S('gasp/breath', -4, -9, 0)] for s in (0, 2)],
    lufs=-11, seconds=1.2)
sound(G + 'open', [
    S('note/church_bell', -12, 0, 0, cut=[0, 2.2], fade_out=1.6), S('note/church_bell', -7, -4, 0, cut=[0, 2.8], fade_out=2), S('note/tubular_bell', -10, -8, .05, cut=[0, 2.4], fade_out=2), S('explosion/huge', -2, 0, 0, cut=[0, 3], fade_out=1.8), S('braam/brass', -5, -3, 0, cut=[.55, 2.6], fade_out=1.5), S('thunder/crack', -1, -4, 0, seed=1, cut=[.12, 2.4], fade_out=1.5), S('page/turn', -3, -5, .1, events=dict(count=6, gap=.3, softer=-1, loose=.5)), S('glass/break', -5, -6, 0)],
      lufs=-7, seconds=4.4, space='cathedral')
# six rings turn into their places from .5 s, one every .35 s; a breath from 3.3 s, and it stops at 4.55 s
sound(G + 'rise', [
    *[S('note/hand_bell', p, -10 + i * .5, .5 + .35 * i, cut=[0, 2], fade_out=1.6) for i, p in enumerate((-12, -9, -5, -2, 0, 3))], S('lock/latch', -7, -2, .5, events=dict(count=6, gap=.35, softer=.5)), S('gate/metal', -5, -6, .1, cut=[.3, 2.2], fade_out=1), S('page/turn', -2, -5, 1.2, events=dict(count=8, gap=.5, faster=.88, softer=.8)),
    S('rise/breath', -1, 0, cut=[.2, 1.5], ends=4.55), S('thunder/crack', -3, -2, reverse=True, cut=[.2, 1.5], fade_in=1.2, ends=4.55), S('note/church_bell', -5, 0, 4.6, cut=[0, 1.2], fade_out=1.2)],
      lufs=-8.5, seconds=6.4, space='cathedral')
sound(G + 'rune', *[[
    S('note/hand_bell', -5 + 4 * s, -3, 0, cut=[0, 1.3], fade_out=1), S('stamp/press', -4, -2, 0), S('magic/cast', 2, -2, 0, cut=[.1, 1.0]), S('match/strike', -8, -5, .02), S('explosion/small', -9, -7, 0)] for s in (0, 1)],
    lufs=-11.5, seconds=1.4)
sound(G + 'seal', [
    S('sword/draw', -5, 0, 0, cut=[.05, 1.0], fade_out=.3), S('note/singing_bowl', 7, -4, .05, cut=[0, 1.8], fade_out=1.2), S('note/hand_bell', -7, -5, .1, cut=[0, 1.6], fade_out=1.2), S('page/turn', -2, -2, 0), S('gasp/breath', -8, -6, .1), S('whoosh/low', 3, -5, 0, cut=[.05, 1], fade_out=.4)],
      lufs=-10.5, seconds=1.9, space='hall')
# also the Winter and Air Guardians'
sound(G + 'shatter', [
    S('break/glass', -4, 0, 0), S('glass/break', -7, 0, .02), S('glass/break', -2, -4, .15, seed=1), S('ice/crack', -5, -2, 0), S('explosion/near', -3, -2, 0), S('glass/clink', 3, -13, .3, scatter=dict(rate=10, rate_to=2, dur=2.3, pitch=8, gain=9)), S('note/church_bell', -5, -7, 0, cut=[0, 2.4], fade_out=2), S('paper/rip', -5, -7, .2), sub(110, 34, .8, -3)],
      lufs=-7.5, seconds=3.6, space='cathedral')
sound(G + 'stagger', [
    S('note/church_bell', -2, 0, 0, cut=[0, 2.4], fade_out=2, bend=[[0, 0], [2, -4]]), S('hit/metal', -6, -1, 0), S('glass/break', -4, -4, .03), S('scream/person', -11, -7, .05, cut=[.2, .9], fade_out=.7, lowpass=2800), S('page/turn', -2, -4, .2, events=dict(count=5, gap=.3, loose=.5)), S('explosion/near', -5, -3, 0)],
      lufs=-9, seconds=2.7, space='hall')
# the edge of a page opens the air, and he is through it
sound(G + 'veil', [
    S('swish/zing', -3, -4, 0), S('paper/rip', -3, -2, 0, cut=[0, .4], fade_out=.15), S('whoosh_fast/whip', -4, 0, 0), S('whoosh/airy', -5, -3, .05), S('note/wine_glass', 3, -12, .02, cut=[0, .8], fade_out=.6), S('gasp/breath', -5, -7, .1), S('cloth/rustle', -3, -6, .05, fade_out=.3)],
      lufs=-11.5, seconds=1.0)
# his library while it lasts, over and over: no beginning and no end
sound(G + 'library', [
    S('note/singing_bowl', -8, -2, 0, cut=[0, 4.5], fade_in=1.2, fade_out=1.6), S('note/singing_bowl', -5, -6, 2.6, cut=[0, 3.4], fade_in=1.0, fade_out=1.2), S('wind/window', -4, -5, 0, cut=[1, 6], fade_in=1.2, fade_out=1.4), S('gasp/breath', -9, -4, .3, events=dict(count=6, gap=.85, loose=.5)), S('gasp/breath', -4, -9, .7, reverse=True, events=dict(count=5, gap=1.0, loose=.5)), S('page/turn', -4, -5, .4, events=dict(count=6, gap=.8, loose=.6))],
      lufs=-15, seconds=5.8, space='cathedral')
# three seals break, the pages fly from 2.2 to 5.4 s, all is drawn in from 4.3 s, and bursts at 5.4 s
sound(G + 'dying', [
    S('glass/break', -5, 0, 1.3, events=dict(count=3, gap=.95, softer=1)), S('note/church_bell', -5, -2, 0, cut=[0, 3], fade_out=2.4, bend=[[0, 0], [2.5, -7]]), S('scream/person', -12, -5, .05, cut=[.2, 1.3], fade_out=1, lowpass=2800), S('page/turn', -1, -2, 2.2, events=dict(count=14, gap=.32, faster=.95, softer=.4)), S('wind/window', 1, -5, 2, cut=[1, 4.6], fade_in=1.5, fade_out=.1),
    S('rise/breath', -1, 0, cut=[.1, 1.5], ends=5.4), S('thunder/crack', -2, -2, reverse=True, cut=[.2, 1.4], fade_in=1, ends=5.4), S('explosion/huge', -2, 2, 5.4, cut=[0, 3], fade_out=1.8), S('note/church_bell', -12, 1, 5.4, cut=[0, 1.7], fade_out=1.6), S('break/glass', -3, 0, 5.42), S('glass/clink', 2, -12, 5.7, scatter=dict(rate=9, rate_to=2, dur=2.2, pitch=8, gain=9)), S('paper/rip', -6, -7, 5.45)],
      lufs=-7, seconds=8.6, space='cathedral')

sound(M + 'idle',
      [S('sigh/person', -9, 0, .1, fade_out=.4), S('gasp/breath', -11, -4, .9), S('page/turn', -3, -4, .5), S('note/singing_bowl', -2, -9, 0, cut=[0, 2.2], fade_in=.3, fade_out=1.4)],
      [S('gasp/breath', -8, 0, 0, reverse=True), S('sigh/person', -12, -1, .7, fade_out=.5), S('note/hand_bell', -9, -11, .3, cut=[0, 1.4], fade_out=1.2), S('page/turn', -4, -5, 1.2, seed=1)],
      lufs=-12, seconds=2.8, space='cathedral')
sound(M + 'hit', *[[
    S('punch/body', -4, 0, 0, seed=s), S('glass/knock', -4, -3, 0, cut=[0, .4]), S('gasp/breath', -4 - s, -3, .02, fade_out=.2), S('paper/rip', -2, -4, 0, seed=s, cut=[0, .5], fade_out=.2), S('glass/break', 2 - s, -8, 0, seed=s, fade_out=.3)] for s in (0, 1, 2)],
    lufs=-11, seconds=.9)
sound(M + 'death', [
    S('scream/person', -9, 0, 0, glide=-14, lowpass=3200), S('note/church_bell', -5, -2, 0, cut=[0, 2.4], fade_out=2), S('glass/break', -5, -2, .1), S('page/turn', -2, -4, .4, events=dict(count=6, gap=.35, loose=.4)), S('sigh/person', -10, -4, 1.2, fade_out=.6)],
      lufs=-8.5, seconds=3.3, space='cathedral')
sound(M + 'spell', *[[
    S('whoosh_fast/' + w, -2, 0, 0), S('note/hand_bell', p, -8, .05, cut=[0, 1], fade_out=.8), S('page/turn', 1, -4, 0, seed=i % 2, cut=[.1, .6], fade_out=.2), S('magic/cast', 1 + i, -4, 0, cut=[.15, 1.0], fade_out=.3)] for i, (w, p) in enumerate((('whip', -5), ('crisp', 0), ('sleeve', -2), ('whistle', 3), ('heavy', -7)))],
    lufs=-11, seconds=.95)

main()
