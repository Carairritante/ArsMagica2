#!/usr/bin/env python3
"""The Nature Guardian's sounds: wood that bends and breaks, leaves, roots, chains and a scythe. How, and what it needs: recorded.py."""
from recorded import S, air, chord, main, sound, sub

G, M = 'guardian/nature/', 'mob/natureguardian/'

CREAK, SWAY = [.4, 1.0], [.1, .6] # where the floorboard and the swing creak

sound(G + 'block', *[[
    S('hit/wood', -5 - s, 0, 0), S('clash/sword', -4, -1, 0, fade_out=.2), S('break/crate', -4, -3, 0, seed=s, cut=[0, .4], fade_out=.1), S('step/leaves', 0, -7, .03, seed=s)] for s in (0, 1)],
    lufs=-10, seconds=.9)
sound(G + 'bloom', [
    S('leather/grab', -6, -2, 0, events=dict(count=4, gap=.14)), S('explosion/small', -7, -1, .1), S('step/leaves', -3, -2, .1, scatter=dict(rate=14, rate_to=4, dur=1.6, pitch=5, gain=8)), *chord('note/marimba', (-12, -5, 0, 4, 7), -5, .1, .09), S('pad/strings', -5, -8, .1, fade_in=.3, fade_out=1), S('swell/air', 2, -6, 0, cut=[.1, 2.6], fade_out=1.2)],
      lufs=-9, seconds=3.2, space='hall')
sound(G + 'charge', [
    S('horse/trot', -6, 0, 0, fade_out=.2), S('horse/neigh', -9, -2, 0, cut=[.5, 1.3], fade_in=.05, fade_out=.4), S('step/leaves', -3, -2, 0, events=dict(count=6, gap=.22, loose=.4)), S('twigs/snap', -5, -3, .1, cut=[0, 1.0]), S('whoosh/low', 1, -3, 0, cut=[.05, 1.0], fade_out=.4)],
      lufs=-9.5, seconds=1.6)
sound(G + 'clang', *[[
    S('clash/sword', -7, 0, 0), S('hit/metal', -7 - s, 0, 0), S('anvil/strike', -5 - s, -4, 0), S('explosion/near', -4, -3, 0), S('chain/rattle', -5, -6, .15, cut=[.1, 1.4], fade_out=.6), S('note/church_bell', -3 - s, -9, 0, cut=[0, 1.8], fade_out=1.5), sub(100, 38, .6, -5)] for s in (0, 2)],
    lufs=-8, seconds=2.5, space='hall')
sound(G + 'crescent', *[[
    S('sword/swing', -4 - s, 0, 0, seed=s), S('swish/zing', -5, -2, 0), S('whoosh_big/jet', -1, -1, 0, cut=[.3, 1.2], fade_out=.4), S('step/leaves', 0, -4, .1, seed=s), S('wind/trees', 1, -5, .05, cut=[5, 6.5], fade_out=1)] for s in (0, 2)],
    lufs=-10, seconds=1.6)
sound(G + 'free', [
    S('twigs/snap', -5, 0, 0, seed=1, cut=[0, .5]), S('break/crate', -5, -1, 0), S('wings/flap', -4, -2, .1, fade_out=.5), *chord('note/marimba', (0, 4, 7, 12), -5, .15, .1), S('chirp/robin', -5, -8, .5, fade_out=.4), S('sigh/person', -2, -6, .2, fade_out=.4)],
      lufs=-10, seconds=2.6, space='hall')
sound(G + 'gather', [
    S('floor/creak', -8, 0, .1, cut=CREAK, events=dict(count=4, gap=.75, faster=.8, softer=1.5)), S('swing/creak', -7, -2, 0, cut=[.1, 1.2], fade_out=.2), S('wind/trees', 0, -1, 0, cut=[3.4, 6.0], fade_in=2, fade_out=.05), S('rise/breath', -2, -1, cut=[0, 1.5], ends=2.7), S('step/leaves', -2, -6, 0, scatter=dict(rate=5, rate_to=24, dur=2.5, pitch=5, gain=8)), S('tree/fall', -4, -3, reverse=True, cut=[.05, 1.0], fade_in=.8, ends=2.7)],
      lufs=-9, seconds=2.75, fade=.05)
sound(G + 'ground', [
    S('break/rock', -8, 0, 0, events=dict(count=4, gap=.35, loose=.5)), S('floor/creak', -9, -1, .1, cut=CREAK, events=dict(count=2, gap=.7)), S('rumble/quake', 0, -3, 0, dur=1.8, fade_in=.1, fade_out=.8), S('twigs/snap', -7, -3, 0, seed=1), S('step/mud', -5, -3, .1, events=dict(count=5, gap=.27, loose=.5))],
      lufs=-9.5, seconds=1.9, over=.45)
sound(G + 'grow', [
    S('floor/creak', -5, 0, 0, cut=CREAK, events=dict(count=2, gap=.55)), S('leather/grab', -4, -2, 0, events=dict(count=6, gap=.2, faster=.95)), S('step/leaves', 0, -4, 0, scatter=dict(rate=8, rate_to=18, dur=1.2, pitch=5, gain=8)), S('rise/air', -4, -6, 0)],
      lufs=-10.5, seconds=1.6)
# the long edge of the scythe first, the weight .06 s after it, and a wood that falls
sound(G + 'harvest', [
    S('sword/draw', -4, 0, 0, cut=[.1, 1.0], fade_out=.4), S('sword/swing', -7, 0, 0, seed=1), S('whoosh_big/jet', -5, 0, 0, cut=[.3, 1.36]), S('explosion/huge', -2, -1, .06, cut=[0, 3], fade_out=1.8), S('tree/fall', -5, -1, .1, cut=[.05, 2.9], fade_out=1), S('thunder/crack', -3, -4, .06, seed=1, cut=[.12, 2.4], fade_out=1.5), S('wind/trees', 0, -5, .2, cut=[5, 8.8], fade_out=2.4), S('clash/sword', -9, -5, 0), sub(80, 28, 1.6, -3, .06)],
      lufs=-7, seconds=4.6, space='hall', over=.4)
sound(G + 'leaves', *[[
    S('step/leaves', 1 - s, 0, 0, seed=s % 2), S('step/leaves', 4, -4, .12, seed=1), S('twigs/snap', 0, -7, .02, seed=s % 2, cut=[0, .3]), S('cloth/rustle', -2, -5, 0)] for s in (0, 2)],
    lufs=-11.5, seconds=.9)
sound(G + 'open', [
    S('tree/fall', -6, 0, 0, cut=[.05, 2.9], fade_out=1), S('cow/moo', -12, 0, .05, cut=[1.2, 2.3], fade_in=.1, fade_out=1, lowpass=2800), S('bear/growl', -9, -2, .05, cut=[2.8, 4.0], fade_out=.8), S('braam/brass', -4, -5, 0, cut=[.55, 2.6], fade_out=1.6), S('explosion/near', -5, -1, 0), S('wind/trees', 0, -4, .2, cut=[5, 8.8], fade_in=.3, fade_out=2.4), *chord('note/marimba', (-12, -5, 0), -7, .05, .1)],
      lufs=-7, seconds=4.3, space='cathedral')
# a bud creaks from 1.0 to 4.4 s, holds at 4.86 s, and opens
sound(G + 'rise', [
    S('wind/trees', -2, -2, 0, cut=[4, 8.3], fade_in=2, fade_out=.05), S('floor/creak', -8, 0, 1.0, cut=CREAK, events=dict(count=7, gap=.62, faster=.95, softer=.6)), S('swing/creak', -9, -3, .4, cut=[0, 2.3], fade_out=.3), S('break/rock', -9, -5, .3, events=dict(count=6, gap=.8, softer=.6, loose=.5)), S('step/leaves', -2, -8, .3, scatter=dict(rate=3, rate_to=20, dur=4.4, pitch=5, gain=8)),
    S('rise/breath', -1, 0, cut=[.2, 1.5], ends=4.86), S('tree/fall', -5, -2, reverse=True, cut=[.05, 1.1], fade_in=.8, ends=4.86), S('explosion/near', -4, 1, 4.9), S('tree/fall', -4, 0, 4.9, cut=[.05, 1.2], fade_out=.5), S('wings/flap', -12, -3, 4.95, cut=[0, .4], fade_out=.2), *chord('note/marimba', (-12, -5), -5, 4.95, .1)],
      lufs=-8, seconds=6.7, space='hall')
sound(G + 'root', *[[
    S('break/rock', -6, 0, 0, seed=s), S('break/crate', -5, -1, .03, seed=s), S('twigs/snap', -6 - s, -2, .02, seed=s, cut=[0, .5]), S('whoosh/plank', -5, -3, 0), S('step/mud', -4, -4, .05), sub(110, 42, .4, -5)] for s in (0, 1)],
    lufs=-9.5, seconds=1.3)
sound(G + 'shatter', [
    S('break/crate', -4, 0, 0), S('break/crate', -8, -1, .1, seed=1), S('hit/metal', -7, -2, 0), S('glass/break', -8, -4, 0), S('chain/rattle', -4, -4, .2, fade_out=.6), S('explosion/near', -4, -1, 0), S('twigs/snap', -3, -7, .3, scatter=dict(rate=3, rate_to=1, dur=1.8, pitch=5, gain=8)), sub(100, 32, .8, -3)],
      lufs=-7.5, seconds=3.1, space='hall')
sound(G + 'stagger', [
    S('cow/moo', -7, 0, 0, cut=[1.6, 2.4], fade_in=.05, fade_out=.8, lowpass=3000), S('bear/growl', -7, -2, .05, cut=[3.2, 4.4], fade_out=.6), S('tree/fall', -3, -1, 0, cut=[.05, 1.4], fade_out=.6), S('hit/wood', -8, -2, 0), S('step/leaves', -3, -6, .2, scatter=dict(rate=9, rate_to=3, dur=1.6, pitch=5, gain=8))],
      lufs=-9, seconds=2.6, space='hall')
sound(G + 'sweep', *[[
    S('sword/swing', -6 - s, 0, 0, seed=s), S('whoosh/heavy', 0, -1, 0, cut=[.15, .7]), S('swish/zing', -7, -4, 0), S('chain/rattle', -2, -7, .1, cut=[.1, .8], fade_out=.3), S('step/leaves', -1, -6, .15, seed=s)] for s in (0, 1)],
    lufs=-10, seconds=1.3)
sound(G + 'throw', [
    S('whoosh/spin', 3, 0, 0, cut=[.5, 2.0], fade_out=.4), S('sword/swing', -5, 0, 0, seed=1), S('whoosh/heavy', 0, -1, 0, cut=[.15, .7]), S('chain/rattle', -1, -5, .05, cut=[.1, 1.4], fade_out=.4), S('bear/growl', -4, -5, 0, cut=[3.0, 3.6], fade_out=.3)],
      lufs=-9.5, seconds=1.5)
sound(G + 'whirl', *[[
    S('whoosh/pipe', -5 - s, 0, 0), S('whoosh/heavy', 2, 0, 0, cut=[.15, .7]), S('sword/swing', -7, -2, .15, seed=s)] for s in (0, 2)],
    lufs=-11.5, seconds=.85)
# he groans, winter takes him from .8 s, a breath from 4.45 s, and spring bursts at 5.8 s
sound(G + 'dying', [
    S('cow/moo', -11, 0, 0, cut=[1.3, 2.4], fade_in=.05, fade_out=1.6, lowpass=2600), S('bear/growl', -10, -2, .1, cut=[2.8, 4.4], fade_out=1.8), S('wind/window', -1, -1, .8, cut=[.6, 5.2], fade_in=1, fade_out=.3), S('ice/crack', -5, -3, 1.6, seed=1, cut=[.1, 1.0], fade_out=.2, events=dict(count=4, gap=.8)), S('floor/creak', -9, -3, 1.2, cut=CREAK, events=dict(count=4, gap=.95)),
    S('rise/breath', -1, 0, cut=[.1, 1.5], ends=5.75), S('explosion/huge', -3, 1, 5.8, cut=[0, 2.6], fade_out=1.6), S('tree/fall', -4, 0, 5.8, cut=[.05, 2.8], fade_out=1), S('step/leaves', -2, -1, 5.9, scatter=dict(rate=20, rate_to=4, dur=3, pitch=6, gain=8)), S('pad/strings', -5, -4, 5.9, fade_in=.3, fade_out=1.5), S('chirp/robin', -4, -9, 7.6, events=dict(count=2, gap=.9), fade_out=.3), S('forest/morning', 0, -4, 6.8, cut=[0, 3.1], fade_in=.8, fade_out=1.4)],
      lufs=-7, seconds=10.0, space='hall')

# what is under the ground comes nearer for .8 s, and is there
sound(G + 'burrow', [
    S('rumble/quake', 1, 0, 0, dur=.85, fade_in=.5, fade_out=.03), S('break/rock', -5, -1, .02, events=dict(count=6, gap=.15, faster=.9, softer=-1.2)), S('twigs/snap', -4, -4, 0, scatter=dict(rate=8, rate_to=22, dur=.75, pitch=5, gain=6)), S('rise/air', -4, -4, ends=.84)],
      lufs=-9.5, seconds=.85, fade=.03)
# autumn comes at 1.85 s, and `open` is what is heard then
sound(G + 'turn', [
    S('floor/creak', -7, -9, .05, cut=CREAK, events=dict(count=4, gap=.48, faster=.85, softer=-1)), S('cow/moo', -13, -13, 0, cut=[1.3, 2.0], fade_in=.2, fade_out=.3, lowpass=2600), S('wind/trees', 1, -10, 0, cut=[3.4, 5.3], fade_in=1.4, fade_out=.04), S('rise/breath', -1, 0, cut=[0, 1.5], ends=1.86), S('step/leaves', -2, -13, 0, scatter=dict(rate=6, rate_to=34, dur=1.75, pitch=5, gain=8)), S('explosion/near', -2, 3, reverse=True, cut=[0, 1.1], fade_in=.8, ends=1.865), S('whoosh/heavy', -4, 2, reverse=True, ends=1.865)],
      lufs=-8.5, seconds=1.87, fade=.03)
# and winter, by `winter`: the frost runs over the wood faster and faster
sound(G + 'freeze', [
    S('ice/crack', -4, -9, 0, cut=[.1, .9], fade_out=.15, events=dict(count=7, gap=.4, faster=.78, softer=-1)), S('wind/window', 0, -9, 0, cut=[.6, 2.5], fade_in=1.4, fade_out=.04), S('floor/creak', -10, -11, .1, cut=CREAK, events=dict(count=3, gap=.6)), S('cow/moo', -14, -13, 0, cut=[1.3, 2.0], fade_in=.2, fade_out=.3, lowpass=2400), S('rise/breath', 1, -1, cut=[0, 1.5], ends=1.86), S('explosion/near', -3, 3, reverse=True, cut=[0, 1.1], fade_in=.8, ends=1.865), S('ice/crack', -3, 3, reverse=True, cut=[.1, 1.0], fade_in=.5, ends=1.865)],
      lufs=-8.5, seconds=1.87, fade=.03)
sound(G + 'winter', [
    S('explosion/huge', -3, 0, 0, cut=[0, 3], fade_out=1.8), S('ice/crack', -8, 0, 0, cut=[.1, 1.2], fade_out=.5), S('glass/break', -9, -2, .02), S('cow/moo', -13, -1, .1, cut=[1.2, 2.4], fade_in=.1, fade_out=1.4, lowpass=2600), S('bear/growl', -10, -2, .08, cut=[2.8, 4.2], fade_out=1), S('wind/gale', -2, -3, .3, fade_in=.8, fade_out=2.5), S('note/church_bell', -8, -8, .05, fade_out=2), S('ice/crack', -2, -8, .9, cut=[.1, .8], fade_out=.2, events=dict(count=4, gap=.7, softer=1.5, loose=.4)), sub(85, 26, 1.8, -3)],
      lufs=-7, seconds=5.4, space='cathedral', over=.4)
# wood as thick as a tower grows out of the ground in 1.9 s, and stands
sound(G + 'treerise', [
    S('rumble/quake', -2, 0, 0, dur=2.3, fade_in=.1, fade_out=.5), S('break/rock', -9, 0, 0, events=dict(count=6, gap=.33, loose=.4)), S('floor/creak', -11, 0, .1, cut=CREAK, events=dict(count=6, gap=.42, faster=.92)), S('swing/creak', -12, -2, .1, cut=[0, 1.4], fade_out=.3), S('tree/fall', -7, -3, reverse=True, cut=[.05, 1.0], fade_in=.8, ends=1.9), S('explosion/near', -7, 0, 1.9), S('hit/wood', -10, 0, 1.9), S('ice/crack', -5, -4, 1.95, cut=[.1, 1.0], fade_out=.3), S('wind/window', -3, -6, .3, cut=[.6, 4.0], fade_in=.8, fade_out=1), sub(70, 30, 1.0, -4, 1.9)],
      lufs=-7.5, seconds=3.8, space='hall', over=.4)
# the roots rear up and come down at 1.4 s, on `slam`
sound(G + 'lift', [
    S('floor/creak', -9, -11, 0, cut=CREAK, events=dict(count=4, gap=.36, faster=.92)), S('leather/grab', -8, -11, 0, events=dict(count=4, gap=.3)), S('break/rock', -7, -11, 0, events=dict(count=3, gap=.25, softer=2)), S('explosion/near', -4, 3, reverse=True, cut=[0, .8], fade_in=.6, ends=1.415), S('whoosh/heavy', -5, 2, ends=1.415, reverse=True, fade_in=.3), S('rise/air', -7, -2, ends=1.41)],
      lufs=-9, seconds=1.42, fade=.03, space='hall')
sound(G + 'slam', *[[
    S('explosion/huge', -2 - s, 0, 0, cut=[0, 2.4], fade_out=1.4), S('hit/wood', -11, 0, 0), S('tree/fall', -7 + s, -1, 0, cut=[1.0, 2.6], fade_out=.8), S('break/rock', -7, -2, .04, seed=s, events=dict(count=4, gap=.16, softer=2, loose=.5)), S('ice/crack', -3 - s, -2, .06, seed=s, cut=[.1, 1.0], fade_out=.3), S('heavy_drop/floor', -6, 0, 0), sub(90, 28, 1.1, -2)] for s in (0, 1)],
    lufs=-7, seconds=2.9, space='hall', over=.45)
# it is cut: it cracks, leans, and is down at 1.25 s
sound(G + 'treefall', [
    S('break/crate', -6, 0, 0), S('twigs/snap', -9, -1, .05, seed=1), S('floor/creak', -11, -1, .15, cut=CREAK, events=dict(count=3, gap=.36, faster=.9)), S('tree/fall', -3, 0, .1, cut=[.05, 1.6], fade_out=.4), S('whoosh/low', -5, -3, .3, fade_out=.3), S('explosion/huge', -3, 1, 1.25, cut=[0, 2.6], fade_out=1.6), S('heavy_drop/floor', -8, 0, 1.25), S('tree/fall', -6, -1, 1.25, cut=[1.0, 2.8], fade_out=1), S('glass/break', -6, -5, 1.28), S('break/crate', -8, -3, 1.4, seed=1, events=dict(count=3, gap=.25, softer=2)), sub(85, 26, 1.4, -2, 1.25)],
      lufs=-7, seconds=4.4, space='hall', over=.4)
# eighteen blocks of steel go around once, in 1.5 s
sound(G + 'reap', [
    S('sword/draw', -8, 0, 0, cut=[.1, .9], fade_out=.4), S('whoosh_big/jet', -7, 0, 0, cut=[.2, 1.5], fade_out=.5), S('whoosh/heavy', -9, 0, .2, events=dict(count=3, gap=.42)), S('whoosh/pipe', -10, -2, .1, events=dict(count=3, gap=.45)), S('sword/swing', -10, -1, 0, seed=1), S('wind/gale', 1, -5, 0, cut=[0, 1.6], fade_in=.3, fade_out=.5), S('break/rock', -4, -7, .1, events=dict(count=7, gap=.2, loose=.5)), S('clash/sword', -11, -5, 1.5, fade_out=.5), sub(75, 40, 1.4, -6)],
      lufs=-8, seconds=2.4, space='hall')

sound(M + 'idle',
      [S('cow/moo', -14, 0, 0, cut=[1.4, 2.1], fade_in=.3, fade_out=.8, lowpass=2400), S('floor/creak', -8, -3, .2, cut=CREAK), S('step/leaves', -2, -8, .1, scatter=dict(rate=6, dur=1.4, pitch=5, gain=8))],
      [S('bear/growl', -10, 0, 0, cut=[2.8, 3.8], fade_in=.3, fade_out=.8), S('swing/creak', -5, -4, 0, cut=SWAY), S('wind/trees', 0, -7, 0, cut=[5, 7], fade_in=.3, fade_out=1)],
      lufs=-12, seconds=2.4, space='hall')
sound(M + 'attack', *[[
    S('bear/growl', -5, 0, 0, cut=[2.9 + .4 * s, 3.5 + .4 * s], fade_out=.3), S('hit/wood', -7, -3, .05), S('horse/neigh', -10, -4, 0, cut=[.6, 1.0], fade_in=.05, fade_out=.3), S('swing/heavy', -4, -2, 0)] for s in (0, 1)],
    lufs=-9, seconds=1.1)
sound(M + 'hit', *[[
    S('hit/wood', -4 - s, 0, 0), S('break/crate', -3, -1, 0, seed=s % 2, cut=[0, .4], fade_out=.1), S('bear/growl', -4, -2, .03, cut=[2.7 + .3 * s, 3.1 + .3 * s], fade_out=.2), S('step/leaves', 0, -7, .03, seed=s % 2)] for s in (1, 2, 3)],
    lufs=-11, seconds=.8)
sound(M + 'death', [
    S('cow/moo', -10, 0, 0, cut=[1.3, 2.4], fade_in=.03, fade_out=1.4, lowpass=2800), S('bear/growl', -8, -1, 0, cut=[2.8, 4.2], fade_out=1.2), S('tree/fall', -4, -1, .3, cut=[.05, 2.6], fade_out=.6), S('step/leaves', -2, -6, .8, scatter=dict(rate=9, rate_to=3, dur=1.8, pitch=5, gain=8))],
      lufs=-8, seconds=3.2, space='hall')
sound(M + 'whirlloop', [
    S('whoosh/heavy', -1, 0, 0, cut=[.05, .7], events=dict(count=8, gap=.4137)), S('whoosh/pipe', -6, -3, .2, events=dict(count=7, gap=.4137)), S('wind/trees', 1, -5, 0, cut=[5, 8.5], fade_in=.05, fade_out=.05)],
      lufs=-11, seconds=3.31, fade=.03)
sound(M + 'winter',
      [S('cow/moo', -16, 0, 0, cut=[1.4, 2.1], fade_in=.3, fade_out=.8, lowpass=2200), S('wind/window', -2, -3, 0, cut=[.6, 3.0], fade_in=.6, fade_out=1), S('ice/crack', -4, -7, .5, cut=[.1, .7], fade_out=.2, events=dict(count=2, gap=.8))],
      [S('bear/growl', -12, 0, 0, cut=[2.8, 3.8], fade_in=.3, fade_out=.8), S('floor/creak', -10, -4, .2, cut=CREAK), S('wind/window', -4, -3, 0, cut=[1, 3.4], fade_in=.6, fade_out=1)],
      lufs=-12, seconds=2.8, space='hall')

main()
