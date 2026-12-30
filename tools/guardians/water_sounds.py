#!/usr/bin/env python3
"""The Water Guardian's sounds: waves, splashes, whales made of wolves, ice and bells. How, and what it needs: recorded.py."""
from recorded import S, air, chord, main, sound, sub

G, M = 'guardian/water/', 'mob/waterguardian/'

sound(G + 'burst', [
    S('splash/big', -5, 0, 0), S('splash/big', -9, 0, .05, seed=1), S('explosion/near', -4, -2, 0), S('waves/rocks', -2, -3, .1, cut=[.8, 3.2], fade_out=1.6), S('hose/spray', -6, -8, .1, cut=[.3, 1.8], fade_out=1.4), S('splash/plunge', -2, -6, .35, events=dict(count=4, gap=.25, softer=-2, loose=.6)), sub(90, 30, 1, -3)],
      lufs=-7.5, seconds=2.8, space='hall', over=.45)
sound(G + 'chill', [
    S('ice/crack', -2, 0, 0, cut=[0, .8], fade_out=.4), S('ice/crack', 3, -3, .1, seed=1, cut=[.1, 1.0], fade_out=.3), S('wind/window', 2, -5, 0, cut=[1.1, 2.6], fade_in=.1, fade_out=.8), S('note/glockenspiel', -1, -13, .1, cut=[0, 1.2], fade_out=1), S('splash/small', -4, -5, 0)],
      lufs=-11, seconds=1.6)
sound(G + 'collapse', [
    S('splash/big', -8, 0, .1), S('splash/big', -4, -1, .35, seed=1), S('water/pour', -10, -3, 0, cut=[0, 1.6], fade_out=.8), S('waves/rocks', -5, -2, 0, cut=[.6, 2.4], fade_in=.1, fade_out=1.4), S('underwater/deep', -5, -6, .2, cut=[3, 5], fade_out=1.5), S('wolf/howl', -14, -8, 0, cut=[.8, 2.0], fade_in=.2, fade_out=1, lowpass=2200)],
      lufs=-9, seconds=2.9, space='hall')
# a blade of water: the edge first, the weight after it
sound(G + 'cut', *[[
    S('sword/swing', -3 - s, 0, 0, seed=s), S('swish/zing', -4, -3, 0), S('hose/spray', -2, -4, .03, cut=[.25, 1.0], fade_out=.6), S('splash/big', -4, -1, .09, seed=s - 1), S('waves/rocks', 0, -6, .1, cut=[.8, 2.4], fade_out=1.2), sub(110, 40, .4, -5, .08)] for s in (1, 2)],
    lufs=-9, seconds=1.9)
sound(G + 'dragon', [
    S('elephant/trumpet', -10, 0, .05, cut=[0, 1.3], fade_out=.6), S('lion/roar', -10, -1, .05, seed=2, cut=[.08, 1.6], fade_out=.7), S('wolf/howl', -9, -4, .1, cut=[.5, 2.0], fade_out=.8), S('splash/big', -6, -2, 0), S('waves/rocks', -3, -3, .1, cut=[.6, 3.2], fade_in=.2, fade_out=1.6), S('hose/spray', -8, -9, .2, cut=[.3, 2.2], fade_out=1.5), S('thunder/roll', 0, -9, 0, cut=[.1, 3], fade_out=1.5)],
      lufs=-7, seconds=3.9, space='hall')
sound(G + 'drank', [
    S('impact/suck', -3, -2, 0, cut=[0, .45]), S('water/plop', -3, 0, .5, fade_out=.5), S('drain/gurgle', -2, -2, .1, cut=[.2, 1.4], fade_out=.5), S('bubble/rise', -3, -3, .5, events=dict(count=2, gap=.5)), S('note/kalimba', 0, -11, .55, events=dict(count=3, gap=.12))],
      lufs=-10, seconds=1.8)
sound(G + 'flood', [
    S('waves/rocks', -5, 0, 0, cut=[.3, 4.3], fade_in=1.2, fade_out=1.6), S('stream/river', -4, -1, 0, cut=[1, 5], fade_in=1, fade_out=1.8), S('underwater/deep', -6, -3, .5, cut=[2, 5.5], fade_in=1, fade_out=1.8), S('splash/big', -9, -2, .8, events=dict(count=4, gap=.9, loose=.5)), S('rumble/quake', -2, -6, 0, dur=5.5, fade_in=1, fade_out=2), S('wolf/howl', -16, -7, 1, cut=[.5, 2.2], fade_in=.8, fade_out=1.4, lowpass=2000), S('thunder/roll', 0, -8, .3, cut=[.1, 5], fade_in=.6, fade_out=2)],
      lufs=-8, seconds=6.0, space='hall')
sound(G + 'freeze', [
    S('ice/crack', -5, 0, 0), S('ice/crack', -1, -1, .2, seed=1, cut=[.05, 1.1]), S('ice/crack', 2, -4, .6, seed=1, events=dict(count=3, gap=.45, softer=-1.5)), S('wind/window', 0, -5, 0, cut=[1.0, 3.2], fade_out=1.2), S('glass/break', -5, -8, .1), S('note/wine_glass', -3, -12, .2, fade_out=1.5), S('explosion/far', -3, -5, 0, seed=1, cut=[0, 1.6], fade_out=1)],
      lufs=-8, seconds=2.9, space='hall')
# it screams, and its jets run until 5.2 s
sound(G + 'fury', [
    S('elephant/trumpet', -8, 0, .05, seed=2, cut=[0, 1.4], fade_out=.5), S('wolf/howl', -7, -3, .1, cut=[.5, 1.8], fade_out=.6), S('scream/person', -11, -8, .1, cut=[.2, 1.2], fade_out=.8, lowpass=3400), S('splash/big', -7, -1, 0),
    S('hose/spray', -5, -1, .8, cut=[.25, 3.5], fade_in=.3, fade_out=.4, spin=dict(rate=10, depth=.6, shape='smooth')), S('stream/river', -2, -2, .7, cut=[1, 5], fade_in=.4, fade_out=.5), S('rocket/launch', -2, -5, .8, cut=[.6, 4.4], fade_in=.4, fade_out=.5), S('splash/big', -8, -4, 1.4, seed=1, events=dict(count=5, gap=.75, loose=.5))],
      lufs=-7, seconds=5.9, space='hall')
# it swells until 2.2 s, and stops
sound(G + 'gather', [
    S('waves/rocks', -2, 0, reverse=True, cut=[.9, 2.9], fade_in=1.6, ends=2.2), S('splash/big', -4, -1, reverse=True, cut=[0, 1.2], fade_in=.6, ends=2.2), S('rise/breath', -1, -3, cut=[.1, 1.5], ends=2.2), S('underwater/deep', 0, -5, 0, cut=[4, 6.2], fade_in=1.2, fade_out=.05), S('water/pour', 0, -8, 0, cut=[0, 1.75]), S('wolf/howl', -14, -8, cut=[.3, 1.2], fade_in=1, ends=2.2, lowpass=2200)],
      lufs=-9, seconds=2.25, fade=0.05)
sound(G + 'geyser', [
    S('explosion/near', -5, -2, 0), S('splash/big', -6, 0, 0), S('hose/spray', -4, -2, .03, cut=[.25, 2.2], fade_out=1.2), S('rocket/launch', 0, -5, 0, cut=[.5, 2.2], fade_out=1), S('splash/plunge', -3, -5, .8, events=dict(count=5, gap=.22, softer=-1.5, loose=.6)), sub(95, 32, .8, -3)],
      lufs=-8.5, seconds=2.3)
# what comes before a move: each swells to the moment it is let go, and stops. The needles, at .95 s
sound(G + 'draw', [
    S('water/pour', 3, -3, 0, cut=[.1, 1.05], fade_in=.3), S('swish/bright', -5, -5, reverse=True, cut=[0, .4], ends=.95), S('note/glass_clink', -5, -9, 0, events=dict(count=7, gap=.125, softer=1.5), cut=[0, .5], fade_out=.4), S('rise/breath', 3, -3, cut=[.4, 1.5], ends=.95), S('splash/plunge', 0, -4, reverse=True, cut=[0, .5], ends=.95)],
      lufs=-12, seconds=1.0, fade=.05)
# the copies: he melts until .7 s, three of him land, and he laughs at it
sound(G + 'split', [
    S('water/pour', -5, -3, 0, cut=[0, .55], fade_in=.2), S('splash/big', -2, -1, reverse=True, cut=[0, .7], fade_in=.3, ends=.7), S('impact/suck', -4, -2, .3, cut=[0, .4]), S('splash/big', -3, 0, .7), S('splash/big', 0, -2, .86, seed=1), S('splash/big', 2, -3, 1.0, seed=2), S('whoosh/low', 3, -4, .6, cut=[.05, .9], fade_out=.3), S('laugh/person', -7, -7, 1.05, cut=[0, 1.2], fade_out=.5, lowpass=2600), S('bubble/rise', -2, -6, 1.1, events=dict(count=4, gap=.16)), sub(100, 40, .4, -5, .7)],
      lufs=-9, seconds=2.4, space='hall')
# the greatest ones, at 1.3 s
sound(G + 'call', [
    S('waves/rocks', -5, 0, reverse=True, cut=[.9, 2.0], fade_in=.8, ends=1.3), S('splash/big', -7, -1, reverse=True, cut=[0, .8], fade_in=.4, ends=1.3), S('underwater/deep', -5, -3, 0, cut=[3, 4.0], fade_in=.5, fade_out=.05), S('rise/breath', -4, -3, cut=[.2, 1.5], ends=1.3), S('wolf/howl', -15, -5, cut=[.4, 1.0], fade_in=.6, ends=1.3, lowpass=2400), S('rumble/quake', 0, -5, 0, dur=1.3, fade_in=1)],
      lufs=-9, seconds=1.35, fade=.05)
# someone fell for a copy
sound(G + 'laugh', [
    S('laugh/person', -6, 0, 0, cut=[0, 1.5], fade_out=.5, lowpass=3400), S('laugh/person', -11, -4, .05, cut=[0, 1.1], fade_out=.5, lowpass=2200), S('bubble/rise', -3, -4, 0, events=dict(count=6, gap=.2, loose=.4)), S('drain/gurgle', -4, -7, .1, cut=[.2, 1.4], fade_out=.5), S('splash/big', -4, -3, 0)],
      lufs=-9, seconds=1.9, space='hall')
# the dragon as it runs by: its body is a river
sound(G + 'serpent', *[[
    S('hose/spray', -8 - s, -3, 0, cut=[.3, 1.6], fade_in=.4, fade_out=.5), S('stream/river', -4, 0, 0, seed=s, cut=[1 + s, 3 + s], fade_in=.4, fade_out=.7), S('whoosh/low', -2, -2, .2, cut=[.05, 1.0], fade_out=.3), S('lion/roar', -7, -5, .15, seed=s, cut=[.08, .9], fade_in=.2, fade_out=.4, lowpass=2000), S('splash/plunge', -5, -5, .1, events=dict(count=5, gap=.28, loose=.6))] for s in (0, 1)],
    lufs=-9.5, seconds=1.9)
# under the flood, as long as it stands: it is played again before it ends
sound(G + 'undertow', [
    S('underwater/deep', -4, 0, 0, cut=[1, 6], fade_in=1.2, fade_out=1.4), S('stream/river', -7, -3, 0, cut=[1, 4.8], fade_in=1.2, fade_out=1.4), S('waves/rocks', -7, -4, .2, cut=[.3, 3.6], fade_in=1.2, fade_out=1.4), S('bubble/rise', -5, -6, .8, events=dict(count=6, gap=.6, loose=.7)), S('wolf/howl', -17, -9, 1.4, cut=[.5, 1.6], fade_in=.8, fade_out=1, lowpass=1500)],
      lufs=-13, seconds=5.4, space='hall')
sound(G + 'hit', *[[
    S('splash/big', -2 - s, 0, 0, seed=s % 2), S('splash/plunge', -5, -2, 0), S('punch/body', -4, -3, 0, seed=s), S('explosion/small', -5, -7, 0), sub(110, 45, .3, -5)] for s in (1, 2)],
    lufs=-10, seconds=1.0)
sound(G + 'hurt', *[[
    S('splash/plunge', -4, 0, 0, seed=s), S('wolf/howl', -4 - 2 * s, -1, .02, cut=[.5, 1.0], fade_in=.05, fade_out=.4, lowpass=3200), S('water/plop', -3, -4, .05, fade_out=.4), S('punch/body', -5, -4, 0, seed=s)] for s in (1, 2, 3)],
    lufs=-11, seconds=1.2)
sound(G + 'melt', [
    S('water/sizzle', -5, 0, 0, fade_out=.6), S('ice/crack', -2, -2, 0, seed=1, cut=[.1, .9]), S('water/pour', -4, -2, .1, cut=[0, 1.1], fade_out=.6), S('drip/drop', -4, -6, .5, events=dict(count=5, gap=.17, loose=.6)), S('splash/small', -5, -4, .1)],
      lufs=-11, seconds=1.6)
sound(G + 'needle', *[[
    S('swish/bright', -2 - s, 0, 0), S('splash/plunge', -1, -1, .08, seed=s), S('water/drop', -3, -5, .1), S('note/glass_clink', 0, -11, .06, cut=[0, .5], fade_out=.4), S('whip/swish', 0, -6, 0)] for s in (0, 2)],
    lufs=-12, seconds=.8)
sound(G + 'open', [
    S('braam/brass', -3, -4, 0, cut=[.55, 2.8], fade_out=1.5), S('wolf/howl', -12, -1, .05, cut=[.5, 2.2], fade_out=1.4, lowpass=2600), S('elephant/trumpet', -12, -3, .05, cut=[0, 1.3], fade_out=.8), S('splash/big', -7, 0, 0), S('waves/rocks', -4, -2, .1, cut=[.7, 3.6], fade_out=2), S('explosion/far', -3, -3, 0, cut=[0, 2.5], fade_out=1.4), *chord('note/hand_bell', (-12, -5, 0), -13, .1, .15, cut=[0, 3], fade_out=2.5)],
      lufs=-7, seconds=4.4, space='cathedral')
# the water climbs until 4.15 s, with three things that fall into it, and opens
sound(G + 'rise', [
    S('stream/river', -5, -2, 0, cut=[2, 5.1], fade_in=2, fade_out=.05), S('underwater/deep', -6, -4, 0, cut=[3, 5.9], fade_in=2, fade_out=.05), S('splash/big', -6, -1, .9, events=dict(count=3, gap=.6, softer=1)), S('waves/rocks', -4, -1, reverse=True, cut=[.9, 3.2], fade_in=2.2, ends=4.15), S('swell/gong', -6, -8, cut=[0, 2.5], ends=4.15),
    S('rise/breath', -2, -2, cut=[0, 1.5], ends=4.15), S('splash/big', -7, 1, 4.15, seed=1), S('explosion/near', -5, -2, 4.15), S('wolf/howl', -12, -2, 4.25, cut=[.5, 1.5], fade_in=.1, fade_out=.9, lowpass=2800), S('waves/rocks', -3, -4, 4.25, cut=[.9, 2.9], fade_out=1.5), sub(80, 30, 1.2, -3, 4.15)],
      lufs=-8, seconds=6.4, space='hall')
sound(G + 'shatter', [
    S('glass/break', -4, 0, 0), S('ice/crack', -3, -1, 0), S('splash/big', -5, 0, .05), S('break/glass', -2, -4, .03), S('explosion/near', -3, -3, 0), S('glass/clink', 5, -14, .3, scatter=dict(rate=8, rate_to=2, dur=1.6, pitch=7, gain=8)), S('waves/rocks', 0, -7, .2, cut=[.9, 2.9], fade_out=1.6), sub(110, 35, .7, -4)],
      lufs=-7, seconds=2.9, space='hall')
# a whirl, held from .7 to 4.8 s
sound(G + 'spin', [
    S('stream/river', -2, 0, 0, cut=[1, 6], fade_in=.7, fade_out=.9, spin=dict(rate=3.4, depth=.6, shape='smooth')), S('hose/spray', -7, -4, 0, cut=[.3, 3.8], fade_in=.7, fade_out=.9, spin=dict(rate=3.4, depth=.7, shape='smooth')), S('drain/gurgle', -5, -5, .3, cut=[.2, 2.2], fade_in=.4, fade_out=.5), S('whoosh/low', 2, -3, .4, cut=[.05, .9], events=dict(count=8, gap=.58)), S('underwater/deep', -5, -5, 0, cut=[3, 7], fade_in=.7, fade_out=1), S('splash/plunge', -4, -8, .5, events=dict(count=12, gap=.38, loose=.7))],
      lufs=-9.5, seconds=5.6)
sound(G + 'through', [
    S('water/plop', -4, 0, 0, fade_out=.4), S('splash/plunge', -5, -1, 0), S('bubble/rise', -2, -4, .1), S('note/kalimba', -5, -11, 0, cut=[0, .8], fade_out=.6)],
      lufs=-11.5, seconds=1.0)
# a wall of water that comes from .3 s, breaks at .9 s and runs out
sound(G + 'wave', [
    S('waves/rocks', -6, 0, 0, cut=[.2, 3.5], fade_in=.9, fade_out=2), S('stream/river', -5, -2, 0, cut=[1, 4.4], fade_in=1, fade_out=2.2), S('whoosh/low', -3, -2, 0, cut=[.0, 1.0], fade_out=.4), S('splash/big', -9, 0, .9, seed=1), S('splash/big', -5, -1, 1.1, events=dict(count=4, gap=.35, loose=.4)), S('explosion/huge', -5, -2, .9, cut=[0, 2.5], fade_out=1.6), S('hose/spray', -6, -9, 1, cut=[.3, 2.6], fade_in=.2, fade_out=2), sub(80, 28, 1.4, -3, .9)],
      lufs=-7, seconds=5.2, space='hall', over=.4)
# he comes apart, holds, is drawn in from 4.1 s, and bursts at 5.2 s; bells after it
sound(G + 'dying', [
    S('wolf/howl', -10, 0, 0, cut=[.45, 3.2], fade_out=2, lowpass=3000), S('elephant/trumpet', -11, -3, .05, seed=2, glide=-14), S('water/pour', -8, -4, .8, cut=[0, 1.7], fade_in=.3), S('splash/big', -7, -3, .1, events=dict(count=4, gap=.95, loose=.5)), S('underwater/deep', -5, -6, 1, cut=[3, 6.2], fade_in=1, fade_out=.3),
    S('waves/rocks', -2, 0, reverse=True, cut=[.9, 2.2], fade_in=1, ends=5.2), S('rise/breath', 0, -2, cut=[.2, 1.5], ends=5.2), S('splash/big', -7, 2, 5.2), S('explosion/huge', -2, -1, 5.2, cut=[0, 2.8], fade_out=1.6), S('waves/rocks', -4, -4, 5.4, cut=[.8, 2.8], fade_out=2), *chord('note/glockenspiel', (-12, -5), -15, 5.5, .3, cut=[0, 2.4], fade_out=2)],
      lufs=-7, seconds=8.2, space='cathedral')

sound(M + 'idle',
      [S('wolf/howl', -14, 0, 0, cut=[.4, 1.3], fade_in=.4, fade_out=1, lowpass=2400), S('bubble/rise', -4, -3, .2, events=dict(count=3, gap=.55, loose=.6)), S('underwater/deep', -4, -8, 0, cut=[3, 4.8], fade_in=.3, fade_out=.8)],
      [S('elephant/trumpet', -18, 0, 0, seed=2, cut=[.05, .8], fade_in=.4, fade_out=.8, lowpass=2200), S('water/plop', -5, -3, .1, events=dict(count=2, gap=.8, loose=.5)), S('stream/brook', -2, -8, 0, cut=[2, 4], fade_in=.3, fade_out=.8)],
      lufs=-12, seconds=2.4, space='hall')
sound(M + 'death', [
    S('wolf/howl', -9, 0, 0, cut=[.5, 2.4], fade_out=1.6, lowpass=3000), S('splash/big', -7, -1, .05), S('water/pour', -8, -4, .3, cut=[0, 1.6], fade_out=1), S('elephant/trumpet', -12, -4, .05, glide=-12), S('drain/gurgle', -4, -6, 1.0, cut=[.2, 1.6], fade_out=.8)],
      lufs=-8, seconds=3.2, space='hall')

main()
