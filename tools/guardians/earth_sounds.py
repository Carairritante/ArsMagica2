#!/usr/bin/env python3
"""The Earth Guardian's sounds: stone, blasts and a bear in a throat of rock. How, and what it needs: recorded.py."""
from recorded import S, air, main, sound, sub

G, M = 'guardian/earth/', 'mob/earthguardian/'

sound(G + 'crack', *[[
    S('break/rock', -4, 0, 0, seed=s), S('break/rock', -10, -3, .06, seed=s + 1), S('ice/crack', -8, -5, 0, seed=s % 2, cut=[0, .7], fade_out=.3), S('hit/wood', -9, -4, 0), S('explosion/far', -4, -6, 0, seed=1, cut=[0, 1], fade_out=.6),
    S('step/gravel', -3, -9, .25, scatter=dict(rate=9, rate_to=2, dur=1.1, pitch=4, gain=8))] for s in (1, 2)],
    lufs=-10, seconds=1.55)
sound(G + 'impact', *[[
    S('explosion/near', -5, 0, 0), S('break/rock', -8, -1, 0, seed=s), S('break/rock', -3, -5, .1, seed=s + 1), S('explosion/far', -3, -2, 0, seed=1, cut=[0, 2], fade_out=1), S('heavy_drop/floor', -6, -4, 0), sub(95, 30, 1, -2),
    S('break/rock', 1, -11, .3, scatter=dict(rate=6, rate_to=2, dur=1.3, pitch=5, gain=8))] for s in (1, 3)],
    lufs=-7.5, seconds=2.6, over=.45)
sound(G + 'whoosh', *[[
    S('swing/heavy', -5, 0, 0, seed=s), S('whoosh/plank', -6, -2, .05, seed=s), S('whoosh_fast/heavy', -4, 0, 0), S('whoosh/heavy', -1, -4, 0, cut=[.15, .7])] for s in (1, 2)],
    lufs=-12, seconds=.75)
# the ground shakes, seventeen pieces snap on between 1.45 and 3.75 s, closer and closer, and its core wakes at 5.2 s
sound(G + 'rise', [
    S('rumble/quake', -3, -3, 0, dur=4.4, fade_in=1.2, fade_out=.8), S('explosion/far', -5, -4, 0, cut=[0, 3], fade_in=.3, fade_out=1.5), S('break/rock', -7, -6, .3, seed=3), S('break/rock', -10, -6, .8, seed=5),
    S('break/rock', -5, 0, 1.45, cut=[0, .5], fade_out=.2, events=dict(count=17, gap=.235, faster=.93, softer=.25)), S('hit/wood', -10, -5, 1.45, events=dict(count=17, gap=.235, faster=.93, softer=.25)),
    S('bear/growl', -10, -4, 3.5, cut=[2.2, 3.2], fade_in=.8, fade_out=.1), S('thunder/crack', -4, -5, reverse=True, cut=[.2, 1.1], fade_in=.6, ends=5.2),
    S('bass_drum/orchestral', -4, 0, 5.2, cut=[0, 1], fade_out=.6), S('explosion/near', -6, -2, 5.2), sub(80, 32, .9, -3, 5.2)],
      lufs=-8, seconds=6.2, space='hall')
sound(G + 'roar', [
    S('bear/growl', -7, 0, 0, cut=[2.7, 4.3], fade_in=.05, fade_out=.8), S('lion/roar', -9, -1, .03, seed=1, cut=[.08, 1.7], fade_out=.6), S('lion/roar', -13, -4, .1, seed=2, cut=[.1, 1.5], fade_out=.8), S('elephant/trumpet', -15, -6, .1, cut=[.05, 1.2], fade_out=.8, lowpass=3000),
    S('cow/moo', -9, -6, 0, cut=[1.2, 2.3], fade_in=.1, fade_out=.8), S('break/rock', -7, -5, 0, events=dict(count=5, gap=.45, softer=-2, loose=.5)), S('rumble/quake', -2, -8, 0, dur=3, fade_out=1.5), S('thunder/roll', 0, -9, .1, cut=[.1, 3.2], fade_out=1.5)],
      lufs=-6.5, seconds=3.9, space='hall', over=.3)
sound(G + 'shatter', [
    S('explosion/huge', -4, -1, 0, cut=[0, 3], fade_out=1.5), S('break/rock', -3, 0, 0, seed=1), S('break/rock', -8, -1, .08, seed=2), S('break/crate', -6, -5, 0), S('thunder/crack', -3, -4, 0, seed=1, cut=[.12, 2.5], fade_out=1.5),
    S('break/rock', 0, -7, .3, scatter=dict(rate=9, rate_to=2, dur=2.2, pitch=6, gain=8)), S('step/gravel', -4, -8, .4, scatter=dict(rate=14, rate_to=3, dur=2.6, pitch=5, gain=9)), sub(85, 28, 1.5, -2)],
      lufs=-7, seconds=3.8, space='hall', over=.45)
# stones climb and grind until 4.6 s, and stop
sound(G + 'gather', [
    S('roll/drum', 0, -1, cut=[.2, 4.7], ends=4.6, fade_in=.5), S('rumble/quake', -1, -4, 0, dur=4.6, fade_in=3), S('break/rock', -6, -5, .5, events=dict(count=12, gap=.6, faster=.88, softer=.6)), S('cymbal/reverse', -7, -6, cut=[.1, 1.5], ends=4.6),
    S('thunder/crack', -4, -3, reverse=True, cut=[.2, 1.6], fade_in=1, ends=4.6), S('bear/growl', -12, -5, cut=[2.0, 3.6], fade_in=1.5, fade_out=.05, ends=4.6), S('step/gravel', -5, -10, 0, scatter=dict(rate=5, rate_to=22, dur=4.4, pitch=5, gain=8))],
      lufs=-9, seconds=4.65, space='hall', fade=0.05)
# a fist drawn back: stone grinds and swells until the blow falls at .78 s
sound(G + 'charge', [
    S('rumble/quake', 1, -2, 0, dur=.8, fade_in=.35, fade_out=.03), S('break/rock', -8, -5, .02, seed=2, cut=[0, .5], fade_out=.2), S('step/gravel', -4, -7, 0, scatter=dict(rate=8, rate_to=26, dur=.72, pitch=4, gain=6)),
    S('thunder/crack', -2, -1, reverse=True, cut=[.2, .9], fade_in=.4, ends=.78), S('bear/growl', -9, -5, cut=[2.3, 2.9], fade_in=.3, fade_out=.03, ends=.78)],
      lufs=-11.5, seconds=.8, fade=.03)
# a fist of rock meets something
sound(G + 'punch', *[[
    S('punch/body', -9, 0, 0, seed=s), S('break/rock', -5, 0, 0, seed=s + 1), S('explosion/near', -2, -4, 0, cut=[0, .8], fade_out=.5), S('hit/wood', -10, -3, 0), S('heavy_drop/floor', -4, -3, 0), sub(110, 38, .5, -3),
    S('step/gravel', -2, -10, .12, scatter=dict(rate=14, rate_to=3, dur=.7, pitch=5, gain=8))] for s in (1, 2)],
    lufs=-8.5, seconds=1.2, over=.45)
# one spike breaks through the ground
sound(G + 'spike', *[[
    S('break/rock', -2, 0, 0, seed=s), S('break/rock', -9, -3, .03, seed=s + 2), S('swing/heavy', -2, -4, 0, seed=s % 2), S('explosion/far', 1, -7, 0, seed=1, cut=[0, .7], fade_out=.4), S('step/gravel', -2, -9, .1, scatter=dict(rate=16, rate_to=3, dur=.5, pitch=5, gain=8))] for s in (1, 3)],
    lufs=-11, seconds=.8)
# it drags itself over the ground
sound(G + 'step', *[[
    S('rumble/quake', 2, -3, 0, dur=.7, fade_in=.12, fade_out=.4), S('step/gravel', -6, 0, .02, scatter=dict(rate=18, rate_to=6, dur=.55, pitch=4, gain=7)), S('break/rock', -9, -8, .1, seed=s, cut=[0, .4], fade_out=.2), S('heavy_drop/floor', -7, -6, .08)] for s in (2, 4)],
    lufs=-17, seconds=.85)
# half its life gone: its stone splits three times and all of it swells until it bursts at 1.72 s
sound(G + 'enrage', [
    S('break/rock', -5, -2, .02, seed=3), S('break/rock', -7, -1, .7, seed=1), S('break/rock', -4, 0, 1.2, seed=5), S('ice/crack', -9, -5, .7, cut=[0, .7], fade_out=.3), S('rumble/quake', -1, -2, 0, dur=1.74, fade_in=1.2, fade_out=.03),
    S('bear/growl', -10, -2, cut=[2.0, 3.0], fade_in=.9, fade_out=.04, ends=1.72), S('thunder/crack', -4, 0, reverse=True, cut=[.2, 1.2], fade_in=.8, ends=1.72), S('cymbal/reverse', -5, -7, cut=[.4, 1.5], ends=1.72)],
      lufs=-9, seconds=1.74, space='hall', fade=.03)
# fire breaks out of the ground
sound(G + 'erupt', [
    S('explosion/huge', -2, 0, 0, cut=[0, 2], fade_out=1.2), S('explosion/near', -7, -2, .05), S('break/rock', -6, -3, 0, seed=4), S('whoosh/heavy', -5, -3, .05), S('thunder/roll', 1, -7, .1, cut=[.1, 2.4], fade_out=1.2),
    S('break/rock', -1, -10, .3, scatter=dict(rate=9, rate_to=2, dur=1.8, pitch=5, gain=8)), sub(90, 30, 1.2, -2)],
      lufs=-7.5, seconds=2.9, space='hall', over=.45)
# nine standing stones are torn out of the ground
sound(G + 'raise', [
    S('rumble/quake', 0, -2, 0, dur=1.5, fade_in=.15, fade_out=.8), S('break/rock', -7, -1, .03, events=dict(count=9, gap=.09, faster=1.0, softer=.4, loose=.4)), S('step/gravel', -4, -6, 0, scatter=dict(rate=22, rate_to=5, dur=1.3, pitch=5, gain=8)), S('explosion/far', -3, -5, 0, seed=1, cut=[0, 1.4], fade_out=.8), S('rise/breath', -4, -7, cut=[.1, 1.1], ends=1.2)],
      lufs=-10, seconds=1.9, space='hall')
# the mountain comes down
sound(G + 'judgement', [
    S('explosion/huge', -7, 0, 0, cut=[0, 3.4], fade_out=2), S('explosion/near', -8, 0, 0), S('explosion/huge', -1, -4, .16, seed=1, cut=[0, 2.5], fade_out=1.5), S('thunder/crack', -5, -2, 0, seed=1, cut=[.12, 3], fade_out=2), S('break/rock', -8, -1, .02, seed=1), S('break/rock', -4, -2, .2, seed=5), S('heavy_drop/floor', -9, -2, 0),
    S('break/rock', -3, -7, .4, scatter=dict(rate=10, rate_to=2, dur=3, pitch=6, gain=8)), S('step/gravel', -5, -9, .5, scatter=dict(rate=16, rate_to=3, dur=3.2, pitch=5, gain=9)), S('rumble/quake', -4, -5, .1, dur=3.6, fade_out=2.5), sub(75, 24, 2.2, 0)],
      lufs=-6, seconds=4.6, space='hall', over=.45)
# its six plates find their places again, one after another
sound(G + 'mend', [
    S('break/rock', -4, 0, .3, cut=[0, .4], fade_out=.2, events=dict(count=6, gap=.1, softer=-.5)), S('hit/wood', -8, -3, .3, events=dict(count=6, gap=.1, softer=-.5)), S('step/gravel', -4, -6, 0, scatter=dict(rate=10, rate_to=24, dur=.8, pitch=4, gain=7)), S('thunder/crack', -1, -5, reverse=True, cut=[.2, .8], fade_in=.4, ends=.85), S('bass_drum/orchestral', -3, -3, .86, cut=[0, .6], fade_out=.4)],
      lufs=-10.5, seconds=1.5, space='hall')
# he falls to his knees at .85 s, his stones float from 1.3 s, are drawn in from 3.94 s, and burst at 4.9 s
sound(G + 'dying', [
    S('bear/growl', -11, -2, 0, cut=[3.0, 4.6], fade_out=1.4), S('lion/roar', -14, -4, 0, seed=1, cut=[.1, 1.3], fade_out=1), S('explosion/near', -7, -3, .85), S('break/rock', -9, -3, .85, events=dict(count=3, gap=.22, softer=-2)),
    S('swell/gong', -6, -8, 1.3, cut=[1, 3.6], fade_in=1, fade_out=.4), S('break/rock', 0, -13, 1.4, scatter=dict(rate=4, rate_to=14, dur=3.3, pitch=5, gain=8)), S('rise/breath', -2, -3, cut=[.1, 1.5], ends=4.9), S('thunder/crack', -3, -2, reverse=True, cut=[.2, 1.3], fade_in=.8, ends=4.9),
    S('explosion/huge', -3, 0, 4.9, cut=[0, 3.2], fade_out=1.6), S('break/rock', -6, -1, 4.92, events=dict(count=6, gap=.2, softer=-2, loose=.6)), S('break/glass', -6, -7, 4.92), sub(80, 28, 1.6, -2, 4.9)],
      lufs=-7, seconds=8.1, space='hall', over=.4)

sound(M + 'idle',
      [S('bear/growl', -11, 0, 0, cut=[2.8, 3.8], fade_in=.3, fade_out=.6), S('break/rock', -9, -8, .2, events=dict(count=3, gap=.4, loose=.6)), S('rumble/quake', -3, -10, 0, dur=1.8, fade_in=.3, fade_out=.8)],
      [S('cow/moo', -13, 0, 0, cut=[1.0, 1.9], fade_in=.3, fade_out=.6, lowpass=2600), S('bear/growl', -9, -4, .1, cut=[3.4, 4.3], fade_in=.2, fade_out=.5), S('step/gravel', -6, -8, .1, scatter=dict(rate=6, dur=1.5, pitch=4, gain=8))],
      lufs=-12, seconds=2.3, space='hall')
sound(M + 'attack', [
    S('bear/growl', -6, 0, 0, cut=[2.8, 3.6], fade_out=.4), S('lion/roar', -8, -2, .02, seed=2, cut=[.1, .9], fade_out=.4), S('break/rock', -7, -5, .05, seed=1), S('swing/heavy', -5, -5, .1)],
      lufs=-8.5, seconds=1.7, space='hall')
sound(M + 'hit', *[[
    S('break/rock', -3 - s, 0, 0, seed=s), S('hit/wood', -7, -3, 0), S('punch/body', -5, -3, 0, seed=s), S('bear/growl', -6, -4, .03, cut=[2.7 + .3 * s, 3.1 + .3 * s], fade_out=.2)] for s in (1, 2, 3)],
    lufs=-11, seconds=.95)
sound(M + 'death', [
    S('bear/growl', -8, 0, 0, cut=[2.8, 4.4], fade_out=1.2), S('elephant/trumpet', -15, -5, .1, seed=2, cut=[.1, 1.0], fade_out=.8, lowpass=2600), S('break/rock', -8, -3, .3, events=dict(count=4, gap=.4, softer=1)), S('explosion/far', -4, -5, .2, seed=1)],
      lufs=-8, seconds=2.9, space='hall')

main()
