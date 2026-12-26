#!/usr/bin/env python3
"""The Winter Guardian's sounds: ice, snow, a storm in the mountains and a bear. How, and what it needs: recorded.py.
His whoosh and impact are the Earth Guardian's, his shatter, gather and stagger the Arcane Guardian's (sounds.json)."""
from recorded import S, air, chord, main, sound, sub

G, M = 'guardian/winter/', 'mob/winterguardian/'

sound(G + 'avalanche', [
    S('explosion/far', -3, 0, 0, seed=1, fade_out=1), S('thunder/roll', 2, -1, 0, cut=[.1, 2.8], fade_out=1.2), S('step/snow', -7, -3, 0, scatter=dict(rate=26, rate_to=6, dur=2, pitch=4, gain=8)), S('break/rock', -7, -2, .1, events=dict(count=5, gap=.25, loose=.6, softer=-1)), S('hail/roof', -5, -6, .1, cut=[4, 5.8], fade_out=1.2), S('ice/crack', -5, -3, 0), sub(80, 30, 1.4, -3)],
      lufs=-8, seconds=2.4, space='hall', over=.45)
sound(G + 'charge', [
    S('bear/growl', -5, 0, 0, cut=[3.0, 4.0], fade_out=.4), S('step/snow', -8, -1, 0, events=dict(count=5, gap=.22)), S('break/rock', -9, -3, 0, events=dict(count=5, gap=.22)), S('wind/gale', 2, -5, 0, cut=[1.6, 3.1], fade_out=.4)],
      lufs=-9.5, seconds=1.3)
sound(G + 'cut', [
    S('sword/swing', -5, 0, 0, seed=1), S('swish/zing', -6, -2, 0), S('ice/crack', -3, 0, .06), S('glass/break', -4, -5, .07), S('wind/window', 2, -4, .05, cut=[1.2, 2.8], fade_out=1.2), S('explosion/near', -4, -4, .06), sub(110, 38, .5, -4, .06)],
      lufs=-8.5, seconds=1.8)
sound(G + 'dock', [
    S('ice/crack', -6, 0, 0, cut=[0, .5], fade_out=.2), S('hit/metal', -7, -2, 0), S('ice/cubes', -7, -4, .03, cut=[0, .5], fade_out=.2), S('punch/body', -6, -3, 0)],
      lufs=-11, seconds=.8)
# white from end to end, and he breaks out of nothing
sound(G + 'freeze', [
    S('ice/crack', -6, 0, 0), S('ice/crack', -2, -1, .15, seed=1, cut=[.05, 1.1]), S('ice/crack', 2, -4, .5, seed=1, events=dict(count=4, gap=.4, softer=-1.5)), S('wind/window', -1, -3, 0, cut=[1.0, 3.6], fade_out=1.5), S('explosion/far', -4, -3, 0, seed=1), S('swell/gong', 3, -10, 0, cut=[1.5, 5], fade_out=2), S('note/wine_glass', -8, -13, .2, fade_out=1.5)],
      lufs=-8.5, seconds=3.1, space='hall')
sound(G + 'grab', [
    S('ice/crack', -5, 0, .05, cut=[0, .6], fade_out=.2), S('knuckles/crack', -5, -3, 0, cut=[0, .6]), S('bear/growl', -4, -3, 0, cut=[3.1, 3.8], fade_out=.3), S('impact/suck', -4, -2, 0, fade_out=.2), S('step/snow', -6, -3, .1, events=dict(count=3, gap=.14))],
      lufs=-10, seconds=1.3)
sound(G + 'launch', [
    S('whoosh_big/jet', 0, 0, 0, cut=[.3, 1.2], fade_out=.3), S('explosion/small', -6, -1, 0), S('ice/crack', 0, -3, 0, cut=[0, .5], fade_out=.2), S('whoosh/pass', 2, -3, .2, cut=[.4, 1.4]), S('wind/gale', 4, -7, .1, cut=[1.6, 3.2], fade_out=.8)],
      lufs=-9.5, seconds=1.5)
sound(G + 'melt', [
    S('ice/crack', -4, 0, 0, seed=1, cut=[.05, 1.1]), S('water/sizzle', -7, -3, .1, fade_out=.8), S('water/pour', -5, -3, .3, cut=[0, 1.4], fade_out=.8), S('drip/drop', -5, -6, .8, events=dict(count=6, gap=.2, loose=.6)), S('bear/growl', -9, -4, 0, cut=[3.6, 4.6], fade_out=.8)],
      lufs=-10, seconds=2.3)
# the storm climbs until 4.22 s, ice closing in it from 1.2 to 3.6 s; then he stands up
sound(G + 'rise', [
    S('wind/gale', -2, 0, 0, cut=[14.3, 18.0], fade_in=2.4, fade_out=.05), S('wind/window', 0, -1, 0, cut=[.3, 4.5], fade_in=1.5, fade_out=.05), S('ice/crack', -5, 0, 1.2, cut=[0, .6], fade_out=.2, events=dict(count=8, gap=.44, faster=.94, softer=.6)), S('hail/roof', -3, -8, 0, cut=[4, 7.5], fade_in=2, fade_out=.05), S('rise/breath', -1, -1, cut=[.2, 1.5], ends=4.22), S('cymbal/reverse', -5, -7, cut=[.2, 1.5], ends=4.22),
    S('explosion/near', -5, 0, 4.22), S('glass/break', -6, -2, 4.22), S('ice/crack', -7, 0, 4.24), S('bear/growl', -7, -2, 4.4, cut=[2.9, 3.8], fade_in=.1, fade_out=.5), sub(80, 30, 1.1, -3, 4.22)],
      lufs=-8, seconds=5.8, space='hall')
sound(G + 'roar', [
    S('bear/growl', -3, 0, 0, cut=[2.7, 4.3], fade_in=.05, fade_out=.8), S('lion/roar', -8, -1, .03, seed=2, cut=[.08, 1.7], fade_out=.7), S('wolf/howl', -7, -4, .1, cut=[.5, 1.9], fade_in=.1, fade_out=.8), S('elephant/trumpet', -12, -5, .05, cut=[0, 1.2], fade_out=.6, lowpass=3200), S('wind/gale', 1, -4, 0, cut=[1.6, 5], fade_in=.2, fade_out=1.8), S('ice/crack', -6, -5, .1, events=dict(count=4, gap=.5, softer=-1.5)), S('thunder/roll', 0, -9, 0, cut=[.1, 3], fade_out=1.5)],
      lufs=-6.5, seconds=3.6, space='hall', over=.3)
sound(G + 'spikes', *[[
    S('ice/crack', -4 - s, 0, 0, cut=[0, .6], fade_out=.2, events=dict(count=4, gap=.09, softer=-1)), S('break/rock', -4, -2, .02, seed=s), S('glass/break', -4, -5, .05), S('sword/draw', 0, -7, 0, cut=[.1, .7], fade_out=.3), S('explosion/small', -7, -3, 0)] for s in (0, 2)],
    lufs=-8, seconds=1.5)
# everything slows down and stands still at 4.9 s
sound(G + 'zero', [
    S('wind/gale', -1, -3, 0, cut=[14, 18.6], fade_in=4, fade_out=.05), S('riser/shepard', -8, -7, cut=[.6, 3.6], ends=4.9), S('swell/cymbal', 2, -5, cut=[.3, 4.85], ends=4.9), S('ice/crack', -3, -2, .5, cut=[0, .7], fade_out=.2, events=dict(count=14, gap=.6, faster=.9, softer=.5)), S('wind/window', 3, -3, 0, cut=[.8, 6.6], fade_in=4, fade_out=.05), S('note/wine_glass', -7, -11, reverse=True, cut=[0, 2.4], fade_in=2.5, ends=4.9), S('thunder/crack', -3, -2, reverse=True, cut=[.2, 1.5], fade_in=1, ends=4.9), S('roll/drum', 0, -5, cut=[.2, 4.8], ends=4.9)],
      lufs=-8, seconds=4.95, space='hall', fade=0.05)
# he freezes over by 1.7 s; silence; cracks from 2.4 s; he bursts at 4.8 s
sound(G + 'dying', [
    S('bear/growl', -9, 0, 0, cut=[2.8, 4.0], fade_out=1), S('wolf/howl', -11, -3, .05, cut=[.5, 1.4], fade_out=1.1), S('ice/crack', -4, -1, .2, cut=[0, .6], fade_out=.2, events=dict(count=9, gap=.3, faster=.88, softer=.4)), S('explosion/far', -5, -4, 1.65, seed=1, cut=[0, .8], fade_out=.6),
    S('ice/crack', -1, -4, 2.4, seed=1, cut=[.1, .7], fade_out=.1, events=dict(count=9, gap=.45, faster=.86, softer=1)), S('cymbal/reverse', -4, -6, cut=[.5, 1.5], ends=4.8), S('glass/break', -7, 2, 4.8), S('explosion/huge', -3, 0, 4.8, cut=[0, 3], fade_out=1.8), S('ice/crack', -6, 1, 4.82), S('break/glass', -3, -2, 4.85), S('glass/clink', 4, -13, 5.1, scatter=dict(rate=9, rate_to=2, dur=2.4, pitch=7, gain=9)), S('wind/gale', 0, -6, 5, cut=[1.6, 5], fade_in=.3, fade_out=2.4)],
      lufs=-7, seconds=8.3, space='cathedral', over=.4)

sound(M + 'idle',
      [S('bear/growl', -9, 0, 0, cut=[2.7, 3.7], fade_in=.3, fade_out=.6), S('wind/window', 0, -6, 0, cut=[1.1, 3], fade_in=.4, fade_out=.8)],
      [S('wolf/howl', -14, 0, 0, cut=[.5, 1.3], fade_in=.3, fade_out=.8, lowpass=2600), S('ice/crack', -6, -6, .3, seed=1, cut=[.1, .9]), S('wind/gale', 2, -7, 0, cut=[1.6, 3.6], fade_in=.3, fade_out=.8)],
      lufs=-12, seconds=2.2, space='hall')
sound(M + 'attack', *[[
    S('bear/growl', -3, 0, 0, cut=[2.8 + .4 * s, 3.4 + .4 * s], fade_out=.3), S('swing/heavy', -5, -2, 0), S('ice/crack', -3, -5, .05, cut=[0, .4], fade_out=.1), S('lion/roar', -6, -4, 0, seed=s, cut=[.1, .7], fade_out=.3)] for s in (0, 1)],
    lufs=-9, seconds=1.0)
sound(M + 'hit', *[[
    S('ice/crack', -2 - s, 0, 0, cut=[0, .5], fade_out=.2), S('punch/body', -4, -1, 0, seed=s), S('bear/growl', -3, -3, .03, cut=[2.7 + .3 * s, 3.1 + .3 * s], fade_out=.2)] for s in (1, 2, 3)],
    lufs=-11, seconds=.75)
sound(M + 'death', [
    S('bear/growl', -8, 0, 0, cut=[2.8, 4.4], fade_out=1.3), S('wolf/howl', -12, -3, .1, cut=[.5, 1.8], fade_out=1.4), S('ice/crack', -5, -2, .3, events=dict(count=4, gap=.45, softer=1)), S('glass/break', -7, -4, 1.7), S('wind/gale', 0, -7, .3, cut=[1.6, 4.4], fade_out=1.5)],
      lufs=-8, seconds=3.4, space='hall')

main()
