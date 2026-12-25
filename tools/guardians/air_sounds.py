#!/usr/bin/env python3
"""The Air Guardian's sounds: gales, wings, thrown blades of wind and a falcon. How, and what it needs: recorded.py."""
from recorded import S, air, chord, main, sound, sub

G = 'guardian/air/'

sound(G + 'gust', *[[ # also what he says when he waits
    S('whoosh_big/gust', -2 + 2 * s, 0, 0, cut=[.1, 1.3], fade_out=.4), S('wind/window', 3 - 2 * s, -3, 0, cut=[1.1 + .3 * s, 2.6 + .3 * s], fade_in=.3, fade_out=.6), S('wings/flap', -10, -4, .15, cut=[0, .35], fade_out=.2), S('whoosh/airy', -6, -4, .2)] for s in (0, 1, 2)],
    lufs=-12, seconds=1.3)
sound(G + 'whirl', [
    S('whoosh/rope', 0, 0, 0, events=dict(count=5, gap=.4, softer=-.8)), S('wind/window', 3, -1, 0, cut=[1.1, 3.6], fade_in=.3, fade_out=.8, spin=dict(rate=[3, 6], depth=.6, shape='smooth')), S('swell/air', 0, -4, 0, cut=[.1, 2.2], fade_out=.8), S('step/leaves', 0, -10, .1, scatter=dict(rate=8, dur=1.6, pitch=4, gain=8))],
      lufs=-10, seconds=2.2)
sound(G + 'blade', *[[
    S('sword/swing', 0 - s, 0, 0, seed=s), S('swish/zing', -2, -2, 0), S('whoosh_fast/whistle', -3, -1, 0), S('whoosh/airy', -3, -2, .08), S('knife/swish', -5, -4, .03)] for s in (1, 2)],
    lufs=-10.5, seconds=1.05)
sound(G + 'draw', [
    S('sword/draw', -2, 0, 0, cut=[.02, 1.2], fade_out=.4), S('whoosh_fast/reverse', -4, -2, .1), S('note/triangle', -10, -13, .35, cut=[0, 1.2], fade_out=.8), S('rise/air', 0, -5, 0, fade_out=.3)],
      lufs=-9.5, seconds=1.25)
sound(G + 'step', *[[
    S('whoosh_fast/crisp', -2 - s, 0, 0), S('swish/fast', -3, -1, .02), S('cloth/flag', -2, -4, .02, seed=s, cut=[.1, .5], fade_out=.2), S('blow/puff', -5, -3, .1, cut=[0, .6], fade_out=.3), sub(110, 45, .3, -7, .05)] for s in (0, 1)],
    lufs=-11, seconds=1.0)
# the edge first, the weight .05 s after it
sound(G + 'cut', [
    S('sword/swing', -2, 0, 0, seed=1), S('swish/zing', -5, -1, 0), S('whip/crack', -4, -1, 0, cut=[.18, .8], fade_out=.3), S('pass/flyby', 2, -3, 0, cut=[1.2, 3], fade_out=1), S('explosion/near', -4, -3, .05), S('wind/window', 4, -5, .1, cut=[1.2, 3.2], fade_out=1.3), S('note/triangle', -12, -14, 0, cut=[0, 1.6], fade_out=1.4), sub(105, 35, .7, -3, .05)],
      lufs=-8, seconds=2.2, space='hall')
# he turns faster and faster for 7.2 s
sound(G + 'spin', [
    S('whoosh/heavy', 3, 0, .1, events=dict(count=24, gap=.55, faster=.945, softer=.1)), S('whoosh/rope', 0, -3, 0, events=dict(count=20, gap=.6, faster=.935)), S('wind/gale', 2, -1, 0, cut=[1.3, 9.4], fade_in=2, fade_out=.8, spin=dict(rate=[1.8, 8], depth=.6, shape='smooth')), S('wind/window', 4, -3, 0, cut=[.6, 9.6], fade_in=2, fade_out=.8), S('swell/air', -5, -4, 0, cut=[0, 4.8], fade_out=.8), S('step/leaves', -1, -12, .5, scatter=dict(rate=4, rate_to=14, dur=6, pitch=5, gain=8))],
      lufs=-8.5, seconds=7.2)
sound(G + 'burst', [
    S('explosion/near', -2, 0, 0), S('whoosh_big/jet', -4, 0, 0, cut=[.35, 1.36]), S('wind/gale', 0, -1, .05, cut=[1.6, 4.2], fade_out=1.8), S('thunder/crack', 1, -4, 0, seed=1, cut=[.12, 1.8], fade_out=1.2), S('explosion/far', -2, -3, 0, seed=1, fade_out=1), S('cloth/flag', -7, -5, .1, events=dict(count=3, gap=.35, softer=-2)), sub(95, 30, 1, -3)],
      lufs=-7, seconds=3.1, space='hall', over=.4)
sound(G + 'soar', [
    S('wings/flap', -13, 0, 0, cut=[0, .3], fade_out=.15, events=dict(count=3, gap=.38, softer=-1)), S('cloth/flag', -8, -1, 0, cut=[.1, .7], events=dict(count=3, gap=.38, softer=-1)), S('whoosh_big/cape', -2, -1, 0), S('rise/air', -3, -3, 0), S('wind/window', 4, -5, .2, cut=[1.0, 2.8], fade_in=.4, fade_out=.8)],
      lufs=-10, seconds=2.0)
# a falcon cries, and falls for a second
sound(G + 'dive', [
    S('parrot/squawk', 3, 0, 0, cut=[.52, 1.05], fade_out=.2, bend=[[0, 2], [.45, -4]]), S('crow/caw', 5, -5, .02, cut=[.05, .5], fade_out=.2), S('pass/flyby', 4, 0, 0, cut=[.4, 2.0], fade_out=.3), S('whoosh/pass', 0, -2, .25, cut=[.1, 1.2], fade_out=.3), S('wind/gale', 5, -4, .2, cut=[1.2, 2.8], fade_in=.5, fade_out=.2)],
      lufs=-7.5, seconds=1.4)
# three blows of it, at 1.5, 4.1 and 6.9 s
sound(G + 'storm', [
    S('wind/gale', -2, 0, 0, cut=[0, 8.3], fade_in=1, fade_out=2), S('wind/gale', 3, -2, 0, seed=1, cut=[8, 19], fade_in=1.5, fade_out=2), S('wind/window', 1, -2, 0, cut=[0, 9.8], fade_in=.8, fade_out=2),
    *[S('whoosh/long', -2, 0, t - 1.4, cut=[.2, 2.0], fade_out=.5) for t in (1.5, 4.1, 6.9)], *[S('explosion/far', -3, 0, t, seed=1, cut=[0, 2], fade_out=1) for t in (1.5, 4.1, 6.9)], S('thunder/distant', 1, -4, 1.5, cut=[.2, 7], fade_out=2), S('step/leaves', -2, -13, 0, scatter=dict(rate=9, dur=8.5, pitch=5, gain=9))],
      lufs=-8.5, seconds=9.4, space='hall')
sound(G + 'feather', *[[ # also his hurt
    S('wings/flap', -6 - s, 0, 0, seed=s, cut=[0, .4], fade_out=.2), S('parrot/squawk', -1 - 2 * s, -3, .02, cut=[.55, .95], fade_out=.2), S('punch/body', -2, -4, 0, seed=s), S('whoosh_fast/sleeve', 0, -3, 0), S('cloth/rustle', 0, -7, .15, fade_out=.3)] for s in (0, 1, 2)],
    lufs=-11, seconds=1.1)
# the wind climbs until 4.15 s, with bells that swing in it from 2 s, and opens
sound(G + 'rise', [
    S('wind/gale', 0, 0, 0, cut=[14, 18.1], fade_in=4, fade_out=.05), S('wind/window', 2, -2, 0, cut=[.1, 4.7], fade_in=4, fade_out=.05), S('swell/air', 0, -4, cut=[.0, 3.2], fade_in=2, ends=4.15), S('riser/air', 0, -10, ends=4.15), S('rise/breath', 0, -1, cut=[0, 1.5], ends=4.15), S('wings/flap', -13, -2, 1.2, cut=[0, .3], events=dict(count=6, gap=.55, faster=.9, softer=1)),
    S('note/wind_chime', -4, -11, 2.0, cut=[0, 2], fade_out=1.4, events=dict(count=4, gap=.4)), S('thunder/crack', 0, -5, reverse=True, cut=[.2, 1.2], fade_in=.8, ends=4.15)],
      lufs=-9, seconds=4.2, space='hall', fade=0.05)
sound(G + 'open', [
    S('explosion/near', -4, -1, 0), S('parrot/squawk', -6, -1, .05, cut=[.52, 1.1], fade_out=.2), S('elephant/trumpet', 0, -3, .05, seed=2, cut=[0, 1.1], fade_out=.6), S('wind/gale', 0, 0, .05, cut=[1.4, 5.2], fade_in=.1, fade_out=2.6), S('cloth/flag', -9, -1, .1, cut=[.1, .8], events=dict(count=3, gap=.5, softer=-1)), S('whoosh_big/jet', -5, -1, 0, cut=[.35, 1.36]), *chord('note/hand_bell', (-12, -5, 2), -13, .05, .12, cut=[0, 3.5], fade_out=2.5), sub(85, 30, 1.2, -3)],
      lufs=-7, seconds=4.0, space='cathedral')
# he falls out of the sky, hangs, and the wind takes him away
sound(G + 'dying', [
    S('parrot/squawk', -4, -1, .05, cut=[.52, 1.1], fade_out=.2, bend=[[0, 0], [.8, -9]]), S('elephant/trumpet', -4, -3, .05, seed=2, glide=-14), S('downlifter/air_fall', -2, -3, 0), S('pass/flyby', -3, 0, 0, cut=[.8, 3], fade_out=1), S('wind/window', 1, -1, 0, cut=[1.0, 6.4], fade_out=1.6), S('cloth/flag', -9, -3, .3, events=dict(count=6, gap=.5, softer=-1.5)),
    S('explosion/far', -3, -3, 1.9, seed=1, fade_out=1), S('rise/air', -6, -2, 2.9), S('swell/air', 0, -2, 2.4, cut=[.0, 2.9], fade_in=1, fade_out=.9), *chord('note/wind_chime', (-9, -4), -12, 3.2, .5, cut=[0, 2], fade_out=1.4)],
      lufs=-7.5, seconds=5.4, space='cathedral')

main()
