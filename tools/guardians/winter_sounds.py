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

# ---- what only the end of the fight has. The storm and the titan gather until 1.75 s, and are there
sound(G + 'blizzard', [
    S('wind/gale', -3, -5, 0, cut=[14.6, 16.4], fade_in=1.4, fade_out=.05), S('riser/tension', -5, -10, cut=[1, 2.8], ends=1.75), S('ice/crack', -3, -9, .2, cut=[0, .6], fade_out=.2, events=dict(count=6, gap=.36, faster=.86, softer=-1.5)), S('bear/growl', -8, -3, .2, cut=[2.8, 3.9], fade_in=.4, fade_out=.1),
    S('explosion/near', -5, 0, 1.75), S('bear/growl', -4, 1, 1.78, cut=[2.7, 4.3], fade_in=.03, fade_out=.8), S('wolf/howl', -8, -2, 1.85, cut=[.5, 1.9], fade_in=.1, fade_out=.8), S('glass/break', -6, -4, 1.75), S('wind/gale', 1, -2, 1.75, cut=[1.6, 5.6], fade_in=.1, fade_out=2.2), S('hail/roof', -4, -9, 1.9, cut=[4, 7], fade_out=1.5), sub(85, 30, 1.2, -3, 1.75)],
      lufs=-7, seconds=5.2, space='hall', over=.35)
sound(G + 'titan', [
    S('rumble/quake', -4, -7, 0, cut=[0, 1.4], fade_in=1, fade_out=.05), S('riser/shepard', -10, -9, cut=[1.6, 3.6], ends=1.75), S('ice/crack', -8, -9, .15, seed=1, cut=[.05, .9], fade_out=.2, events=dict(count=7, gap=.34, faster=.82, softer=-1.5)), S('tree/fall', -9, -9, .1, cut=[.1, .8], fade_out=.3),
    S('explosion/huge', -5, 1, 1.75, fade_out=1.5), S('bear/growl', -9, 2, 1.78, cut=[2.7, 4.5], fade_in=.03, fade_out=.9), S('elephant/trumpet', -14, 0, 1.8, cut=[.1, 1.1], fade_out=.6, lowpass=3000), S('lion/roar', -12, 0, 1.8, seed=2, cut=[.08, 1.7], fade_out=.8), S('braam/hit', -3, -7, 1.75, fade_out=1.5), S('break/glass', -7, -2, 1.77), S('pad/glass', 0, -9, 2.2, cut=[.2, 4], fade_out=2), sub(70, 26, 1.8, -2, 1.75)],
      lufs=-6.5, seconds=6.2, space='cathedral', over=.45)
# the ground strains for 1.25 s, and then a ring of it breaks and runs away
sound(G + 'glacier', [
    S('rumble/quake', -2, 0, 0, cut=[0, 1.4], fade_in=.7, fade_out=.04), S('ice/crack', -10, 0, .1, seed=1, cut=[.05, .9], fade_out=.2, events=dict(count=5, gap=.3, faster=.8, softer=-1.5)), S('tree/fall', -5, -5, 0, cut=[.1, .9], fade_out=.2), S('bear/growl', -6, -3, .1, cut=[2.8, 3.7], fade_in=.4, fade_out=.04), S('whoosh_big/reverse', -2, -2, cut=[.1, .9], ends=1.25)],
      lufs=-9, seconds=1.27, space='hall', fade=.04, over=.45)
sound(G + 'wave', *[[
    S('explosion/near', -7 - s, 5, 0, fade_out=1), S('ice/crack', -8, 5, 0, cut=[0, .6], fade_out=.2), S('ice/crack', -4 + s, 0, .12, cut=[0, .5], fade_out=.2, seed=s, events=dict(count=14, gap=.13, loose=.3, softer=1)), S('break/rock', -8, -1, .05, seed=s, events=dict(count=8, gap=.2, loose=.4, softer=1.3)), S('glass/break', -6, -6, .1, events=dict(count=6, gap=.27, loose=.5, softer=1.5)), S('waves/rocks', 0, -5, 0, cut=[.8, 3.2], fade_in=.05, fade_out=1.6), sub(75, 28, 1.0, 3)] for s in (0, 2)],
      lufs=-7.5, seconds=2.4, space='hall', over=.45)
# all the cold there is goes up into one thing: it is whole at 4.55 s, and falls
sound(G + 'moon', [
    S('wind/gale', -5, -2, 0, cut=[14, 17.2], fade_in=3, fade_out=.05), S('riser/shepard', -6, -4, cut=[.2, 3.6], ends=4.55), S('pad/glass', -5, -9, .3, cut=[0, 3.0], fade_in=2, fade_out=.3), S('note/singing_bowl', -7, -16, .7, cut=[0, 2.5], fade_in=.3, fade_out=.5), S('note/singing_bowl', -2, -13, 2.4, cut=[0, 1.9], fade_out=.1),
    S('ice/crack', -5, -8, .7, cut=[0, .6], fade_out=.2, events=dict(count=12, gap=.36, faster=.96, softer=-.7)), S('rumble/quake', -5, -3, 2.0, cut=[0, 1.9], fade_in=1.2, fade_out=.05), S('glass/clink', 3, -14, .6, scatter=dict(rate=2, rate_to=10, dur=3.8, pitch=7, gain=8))],
      lufs=-9, seconds=4.6, space='cathedral', fade=.05)
sound(G + 'moonfall', [
    S('pass/jet', -4, -8, 0, cut=[.2, .85], fade_in=.4, fade_out=.03), S('fall/air', -5, -9, 0, cut=[0, .55], fade_in=.3, fade_out=.03), S('whoosh_big/reverse', -1, -7, cut=[0, .9], ends=.77), S('bear/growl', -9, -10, 0, cut=[3.0, 3.5], fade_out=.05),
    S('explosion/huge', -7, 5, .8, fade_out=1.5), S('explosion/far', -4, 0, .8, fade_out=1.5), S('thunder/crack', -5, -4, .78, cut=[.15, 2.8], fade_out=1.5), S('ice/crack', -10, 2, .8, cut=[0, .8]), S('break/rock', -9, 0, .9, events=dict(count=9, gap=.24, loose=.6, softer=1)), S('break/glass', -6, -1, .82, events=dict(count=3, gap=.5, softer=3)), S('glass/clink', 0, -12, 1.4, scatter=dict(rate=12, rate_to=2, dur=2.8, pitch=8, gain=9)), sub(62, 24, 2.2, 0, .8)],
      lufs=-5.5, seconds=5.4, space='cathedral', over=.5)
sound(G + 'moonbreak', [
    S('fire/whoosh', -4, -2, 0), S('ice/crack', -6, 1, 0, cut=[0, .8]), S('explosion/near', -4, -1, .05), S('glass/break', -8, 1, .05), S('break/glass', -4, 0, .08, events=dict(count=4, gap=.3, softer=2.5)), S('glass/clink', 2, -8, .2, scatter=dict(rate=22, rate_to=3, dur=2.4, pitch=9, gain=9)), S('ice/cubes', -5, -3, .5, cut=[0, 1], fade_out=.4), S('water/sizzle', -5, -7, .2, fade_out=1), S('power_down/synth', -7, -12, .1)],
      lufs=-7, seconds=3.4, space='cathedral')
# a fist out of the clouds: heard for 1.1 s, and then there
sound(G + 'comet', [
    S('pass/jet', -1, 0, 0, cut=[0, 1.1], fade_in=1, fade_out=.03), S('fall/air', -2, -3, .1, cut=[0, .95], fade_in=.8, fade_out=.03), S('whoosh_big/reverse', 0, 0, cut=[0, .9], ends=1.08), S('wind/gale', 5, -5, 0, cut=[14.5, 15.9], fade_in=.6, fade_out=.03), S('ice/crack', 0, -8, .2, cut=[0, .4], events=dict(count=4, gap=.22, softer=-2))],
      lufs=-10, seconds=1.1, fade=.03)
sound(G + 'hammer', *[[
    S('explosion/near', -8 + s, 1, 0, fade_out=1), S('explosion/small', -9, 0, 0), S('ice/crack', -9, 1, 0, seed=s, cut=[0, .8]), S('hit/metal', -12, -5, 0), S('break/rock', -8, -4, .04, seed=s, events=dict(count=6, gap=.17, loose=.6, softer=2)), S('glass/break', -7, -3, .02), S('ice/cubes', -7, -5, .25, cut=[0, .9], fade_out=.4), sub(78, 28, 1.0, 0)] for s in (0, 2)],
      lufs=-7, seconds=1.9, space='hall', over=.5)
sound(G + 'icicle', *[[
    S('swish/zing', 1 - s, -4, 0, cut=[0, .3], fade_out=.1), S('ice/crack', -2 - s, 0, .06, cut=[0, .45], fade_out=.15, seed=0 if s < 4 else 2), S('glass/break', -3 - s, -3, .06), S('punch/body', -7, -2, .06, seed=s), S('ice/cubes', -2 - s, -9, .2, cut=[0, .4], fade_out=.2)] for s in (0, 2, 4)],
      lufs=-11, seconds=.85)
sound(G + 'call', [
    S('wind/gale', 4, 0, 0, cut=[14.6, 16.2], fade_in=.6, fade_out=.05), S('swell/cymbal', 4, -5, cut=[3, 4.7], ends=.95), S('ice/crack', 1, -2, .1, cut=[0, .4], fade_out=.1, events=dict(count=7, gap=.18, faster=.85, softer=-1)), S('wolf/howl', -5, -12, 0, cut=[.5, 1.2], fade_in=.2, fade_out=.1)],
      lufs=-11, seconds=1.0, fade=.05)
# close: the arms go up and freeze thick, 0.85 s; and what a fist drags over the ice
sound(G + 'raise', [
    S('bear/growl', -5, 0, 0, cut=[2.7, 3.35], fade_in=.1, fade_out=.05), S('ice/crack', -4, -1, .05, cut=[0, .5], fade_out=.1, events=dict(count=5, gap=.19, faster=.86, softer=-1)), S('whoosh_fast/reverse', -5, -2, ends=.84), S('step/snow', -7, -3, 0)],
      lufs=-11, seconds=.86, fade=.04)
sound(G + 'chain', [
    S('chain/rattle', -5, 0, 0, seed=1), S('chain/rattle', -8, -2, .5), S('step/snow', -7, -2, 0, scatter=dict(rate=14, rate_to=10, dur=1.8, pitch=4, gain=8)), S('ice/crack', -2, -7, .2, cut=[0, .4], events=dict(count=4, gap=.4)), S('wind/window', 1, -8, 0, cut=[1, 3], fade_out=.6)],
      lufs=-12, seconds=2.1)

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
