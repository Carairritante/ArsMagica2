#!/usr/bin/env python3
"""The Fire Guardian's sounds: flames, blasts, a lion and a bird of prey. How, and what it needs: recorded.py."""
from recorded import S, air, chord, main, sound, sub

G, M = 'guardian/fire/', 'mob/fireguardian/'

BLAZE = [3.8, 7.8] # where the large fire of the recording burns loudest

sound(G + 'bolt', *[[
    S('fire/whoosh', 1 - s, 0, 0, cut=[.05, 1.2], fade_out=.5), S('whoosh_fast/whip', -4, -3, 0), S('explosion/small', -3, -4, 0, seed=s), S('lighter/flick', -5, -10, 0), sub(120, 50, .3, -6)] for s in (1, 3)],
    lufs=-10, seconds=1.2)
sound(G + 'hit', *[[
    S('explosion/small', -5, 0, 0, seed=s), S('fire/whoosh', -2, -3, .02, cut=[.08, 1.1], fade_out=.5), S('explosion/near', 0, -4, 0, cut=[0, .8], fade_out=.4), S('fire/camp', 0, -6, .1, cut=[1 + s, 2 + s], fade_out=.5), sub(110, 40, .4, -4)] for s in (1, 2)],
    lufs=-9.5, seconds=1.4)
sound(G + 'claw', [
    S('sword/swing', -4, -2, 0, seed=1), S('sword/swing', -6, -2, .09, seed=2), S('sword/swing', -3, -2, .18, seed=3), S('fire/whoosh', 2, 0, 0, cut=[.08, .6], fade_out=.2, events=dict(count=3, gap=.09)), S('cloth/tear', -4, -5, .03, cut=[.35, .9], fade_out=.2),
    S('lion/roar', -2, -7, 0, seed=1, cut=[.1, .5], fade_out=.2), S('fire/camp', 0, -8, .3, cut=[1, 2], fade_out=.6)],
      lufs=-9, seconds=1.4)
# he breathes fire until 3.2 s
sound(G + 'breath', [
    S('lion/roar', -7, -5, 0, seed=1, cut=[.1, 1.6], fade_out=.6), S('fire/whoosh', -3, 0, 0, cut=[.05, 1.7], fade_out=.6), S('fire/large', 0, 1, .1, cut=BLAZE[:1] + [7.0], fade_in=.2, fade_out=.6), S('rocket/launch', -2, -3, .1, cut=[.6, 3.4], fade_in=.3, fade_out=.8),
    S('hose/spray', -9, -9, .15, cut=[.3, 2.1], fade_in=.2, fade_out=.8), S('fire/camp', -1, -9, 1.0, cut=[9, 11.5], fade_out=1)],
      lufs=-8, seconds=4.0, space='hall')
sound(G + 'burrow', [
    S('fire/whoosh', -6, -1, 0, cut=[.05, 1], fade_out=.5), S('break/rock', -6, 0, .03, seed=1), S('water/sizzle', -8, -7, .1, fade_out=.4), S('whoosh/low', 3, -3, 0, cut=[.05, .9], fade_out=.4), sub(100, 35, .7, -4)],
      lufs=-10, seconds=1.2)
sound(G + 'burst', [
    S('explosion/huge', -1, 0, 0, cut=[0, 3], fade_out=1.6), S('explosion/near', -3, 0, 0), S('fire/whoosh', -5, -1, .02), S('fire/large', 1, -4, .2, cut=[4, 7], fade_out=1.8), S('thunder/crack', -1, -4, 0, seed=1, cut=[.12, 2.2], fade_out=1.4), S('fire/camp', 0, -8, .4, cut=[9, 11.5], fade_out=1.5), sub(80, 28, 1.4, -2)],
      lufs=-6.5, seconds=3.3, space='hall', over=.45)
# nine blows run along the ground from .03 s, one every .055 s, and fire stands up in them
sound(G + 'eruption', [
    S('explosion/small', -6, 0, .03, events=dict(count=9, gap=.055, softer=.3)), S('break/rock', -7, -2, .03, events=dict(count=9, gap=.055)), S('explosion/huge', -3, -1, .35, cut=[0, 3], fade_out=1.6), S('fire/whoosh', -7, -1, .4), S('fire/large', 0, -2, .5, cut=[3.8, 7.2], fade_in=.3, fade_out=2),
    S('rocket/launch', -4, -6, .4, cut=[.5, 2.8], fade_in=.3, fade_out=1.4), S('break/rock', 0, -11, .8, scatter=dict(rate=8, rate_to=2, dur=2.6, pitch=6, gain=8)), sub(75, 28, 1.6, -3, .4)],
      lufs=-7, seconds=4.2, space='hall', over=.4)
sound(G + 'forge', [
    S('anvil/strike', -5, 0, 0), S('anvil/strike', -9, -4, .01, seed=1), S('hit/metal', -5, -4, 0), S('note/church_bell', -5, -8, 0, cut=[0, 2], fade_out=1.5), S('fire/whoosh', -1, -6, .03, cut=[.08, 1.4], fade_out=.7), S('sparkle/burst', -9, -12, .02), sub(110, 45, .5, -5)],
      lufs=-9.5, seconds=2.5, space='hall')
sound(G + 'gather', [
    S('fire/whoosh', -4, 0, reverse=True, cut=[.1, 1.0], fade_in=.5, ends=1.3), S('rise/breath', 2, -2, cut=[.2, 1.5], ends=1.3), S('riser/swell', 0, -10, cut=[.9, 2.18], ends=1.3), S('lion/roar', -8, -7, cut=[.2, .9], fade_in=.6, ends=1.3), S('heart/beat', -3, -5, .1, cut=[0, .32], events=dict(count=3, gap=.4, faster=.8, softer=1.5))],
      lufs=-8.5, seconds=1.35, fade=0.05)
sound(G + 'ignite', [
    S('gas_stove/ignite', -3, -6, 0, cut=[.2, .6]), S('match/strike', -6, -5, 0), S('fire/whoosh', -1, 0, .08, cut=[.05, 1.4], fade_out=.6), S('explosion/small', -8, -5, .1), S('fire/camp', 0, -8, .3, cut=[1, 2.2], fade_out=.7), sub(100, 45, .4, -6, .1)],
      lufs=-9, seconds=1.4)
sound(G + 'impact', *[[
    S('explosion/near', -4, 0, 0), S('explosion/far', -3, -2, 0, seed=1, cut=[0, 2], fade_out=1), S('break/rock', -5, -2, 0, seed=s), S('fire/whoosh', -4, -3, .05, cut=[.05, 1.5], fade_out=.8), S('fire/camp', 0, -10, .4, cut=[9, 11], fade_out=1.2), sub(95, 30, .9, -2)] for s in (1, 2)],
    lufs=-7.5, seconds=2.4, over=.45)
# a star falls into itself: a heart that beats faster from .3 to 7.2 s, wind that runs inwards, and silence at 7.55 s
sound(G + 'nova', [
    S('heart/beat', -4, 1, .3, cut=[0, .32], events=dict(count=17, gap=.75, faster=.93, softer=.35)), S('bass_drum/orchestral', -4, -5, .3, cut=[0, .5], fade_out=.3, events=dict(count=17, gap=.75, faster=.93, softer=.35)), S('fire/large', -2, -4, 0, cut=[2.2, 8.7], fade_in=5, fade_out=.05),
    S('rocket/launch', -3, -5, 1, cut=[.3, 5.8], fade_in=4.5, fade_out=.05), S('riser/shepard', -7, -7, cut=[.5, 3.6], ends=7.55), S('riser/tension', -9, -9, ends=7.55), S('swell/cymbal', -3, -7, cut=[.5, 4.8], ends=7.55),
    S('thunder/crack', -5, -2, reverse=True, cut=[.2, 1.8], fade_in=1.3, ends=7.55), S('lion/roar', -15, -9, cut=[.1, 1.5], fade_in=1.5, ends=7.5)],
      lufs=-8, seconds=7.8, space='hall')
# a bird that cries over fire and bells
sound(G + 'phoenix', [
    S('parrot/squawk', -4, -1, .02, cut=[.55, 1.05], fade_out=.2, bend=[[0, 3], [.6, -4]]), S('crow/caw', -7, -6, .05, cut=[.05, .5], fade_out=.2), S('elephant/trumpet', 3, -4, .05, seed=2, cut=[.05, 1.0], fade_out=.6), S('fire/whoosh', -5, 0, 0), S('wings/flap', -12, -4, .5, cut=[0, .3], events=dict(count=5, gap=.55, softer=-1)),
    S('fire/large', 1, -4, .3, cut=[3.8, 7.6], fade_in=.3, fade_out=2.2), *chord('note/hand_bell', (-7, 0, 5, 9), -11, .15, .22, cut=[0, 4], fade_out=2.5), S('explosion/near', -5, -5, 0)],
      lufs=-6.5, seconds=5.0, space='cathedral')
sound(G + 'quench', [
    S('water/sizzle', -5, 0, 0, fade_out=.5), S('water/sizzle', -10, -1, .15, fade_out=1), S('splash/big', -3, -2, 0), S('pan/sizzle', -8, -7, .1, cut=[.2, 1.6], fade_out=1.3), S('fire/whoosh', -7, -5, 0, cut=[.05, 1], fade_out=.5), S('lion/roar', -8, -8, .1, cut=[.3, 1.2], fade_out=.8)],
      lufs=-9, seconds=2.8, space='hall')
# rocks clamp on between 1.2 and 3.4 s, all holds its breath, and he catches at 4.3 s
sound(G + 'rise', [
    S('rumble/quake', -3, -4, 0, dur=4.2, fade_in=1, fade_out=.3), S('fire/large', -4, -3, 0, cut=[3.6, 7.0], fade_in=1.5, fade_out=.2), S('break/rock', -6, 0, 1.2, cut=[0, .5], fade_out=.2, events=dict(count=9, gap=.38, faster=.92, softer=.5)), S('explosion/small', -9, -4, 1.2, events=dict(count=9, gap=.38, faster=.92, softer=.5)),
    S('rise/breath', -1, -1, cut=[.4, 1.5], ends=4.3), S('fire/whoosh', -6, -3, reverse=True, cut=[.1, 1.0], fade_in=.6, ends=4.3), S('explosion/huge', -3, 0, 4.3, cut=[0, 1.7], fade_out=.8), S('fire/whoosh', -4, 0, 4.3, cut=[.05, 1.4], fade_out=.6), S('lion/roar', -6, -3, 4.35, seed=1, cut=[.08, 1.2], fade_out=.6), sub(80, 30, 1.2, -3, 4.3)],
      lufs=-7.5, seconds=5.9, space='hall')
sound(G + 'roar', [
    S('lion/roar', -5, 0, .03, seed=1, cut=[.08, 1.7], fade_out=.6), S('lion/roar', -10, -2, .05, seed=2, cut=[.08, 1.6], fade_out=.8), S('elephant/trumpet', -7, -4, .05, seed=2, cut=[.02, 1.1], fade_out=.6), S('scream/person', -9, -9, .1, cut=[.2, 1.0], fade_out=.7, lowpass=3800), S('fire/whoosh', -5, -2, 0),
    S('fire/large', 0, -4, .1, cut=[3.8, 7.2], fade_in=.2, fade_out=2), S('thunder/roll', 0, -9, 0, cut=[.1, 3.4], fade_out=1.6)],
      lufs=-6.5, seconds=4.1, space='hall', over=.3)
sound(G + 'shatter', [
    S('break/rock', -3, 0, 0, seed=1), S('glass/break', -8, -2, 0), S('water/sizzle', -7, -3, .05, fade_out=.8), S('explosion/near', -4, -1, 0), S('break/rock', 0, -8, .25, scatter=dict(rate=9, rate_to=2, dur=1.8, pitch=6, gain=8)), S('fire/camp', 0, -8, .3, cut=[9, 11.3], fade_out=1.2), sub(100, 32, .8, -3)],
      lufs=-7, seconds=2.8, space='hall')
sound(G + 'stagger', [
    S('lion/roar', -7, 0, .05, seed=2, glide=-9), S('break/rock', -7, -1, 0, events=dict(count=3, gap=.3, softer=-1.5)), S('explosion/near', -7, -3, 0), S('fire/whoosh', -8, -6, .1, cut=[.05, 1.3], fade_out=.8), S('hit/metal', -9, -7, 0)],
      lufs=-8.5, seconds=2.7, space='hall')
# a second sun is drawn together, higher and higher, until 6 s
sound(G + 'sun', [
    S('fire/large', -3, -1, 0, cut=[3.6, 8.6], fade_in=3.5, fade_out=.05), S('rocket/launch', -1, -5, 0, cut=[.4, 5.9], fade_in=4, fade_out=.05), S('riser/shepard', -5, -5, cut=[0, 3.6], ends=6), S('swell/cymbal', 0, -6, cut=[0, 4.8], ends=6),
    *chord('note/singing_bowl', (-9, -2, 3), -9, 0, 1.5, cut=[0, 3], fade_in=.4, fade_out=.5), S('roll/drum', 0, -5, cut=[0, 4.8], ends=6), S('fire/whoosh', -5, -3, reverse=True, cut=[.1, 1.4], fade_in=1, ends=6)],
      lufs=-7.5, seconds=6.05, space='hall', fade=0.05)
sound(G + 'whoosh', [
    S('fire/whoosh', -3, 0, 0, cut=[.05, 1.4], fade_out=.6), S('whoosh/low', 4, -2, 0, cut=[.05, .9], fade_out=.3), S('whoosh_big/gust', -2, -4, 0, cut=[.2, 1.2], fade_out=.3), S('fire/large', 2, -8, .1, cut=[4.5, 6], fade_out=1)],
      lufs=-9, seconds=1.8)
# he flares, his armour falls off piece by piece from 1.9 to 4.3 s, and the coal draws its last breath until 5.2 s
sound(G + 'dying', [
    S('lion/roar', -7, 0, 0, seed=2, glide=-10), S('fire/whoosh', -4, -1, 0), S('fire/large', -1, -5, .2, cut=[3.8, 7.2], fade_out=3), S('elephant/trumpet', -10, -6, .2, seed=2, glide=-14), S('explosion/near', -6, -4, 0),
    S('hit/metal', -9, -4, 1.9, events=dict(count=6, gap=.48, loose=.4)), S('break/rock', -6, -3, 1.93, events=dict(count=6, gap=.48, loose=.4)), S('fire/camp', 0, -8, 1.5, cut=[9, 12], fade_out=1.5), S('water/sizzle', -9, -11, 2.4, fade_out=1),
    S('rise/breath', -1, 0, cut=[0, 1.5], ends=5.2), S('fire/whoosh', -7, -3, reverse=True, cut=[.1, 1.2], fade_in=1, ends=5.2)],
      lufs=-6.5, seconds=5.25, space='hall', fade=0.05)

# ---- each of these belongs to one thing alone, and the client stops the long ones when what they belong to is broken (FireSounds)
# the star is let go: all of it at once, a hole in the air behind it, and what is left of the arena raining down
sound(G + 'supernova', [
    S('explosion/huge', -4, 1, .03, cut=[0, 3.2], fade_out=1.8), S('explosion/near', -8, 0, 0), S('thunder/crack', -4, -1, 0, seed=1, cut=[.12, 2.4], fade_out=1.6), S('explosion/far', -5, -1, .25, seed=1, cut=[0, 3], fade_out=2), S('fire/whoosh', -9, -1, .05),
    S('fire/large', -3, -3, .3, cut=[3.6, 7.6], fade_in=.3, fade_out=3), S('rocket/launch', -6, -5, .2, cut=[.5, 3.6], fade_out=2.2), S('note/church_bell', -14, -9, .02, cut=[0, 3.5], fade_out=3), S('break/rock', -3, -8, 1.0, scatter=dict(rate=11, rate_to=2, dur=3.2, pitch=7, gain=8)), S('riser/swell', -6, -8, reverse=True, cut=[.2, 2.1], at=.1, fade_out=1), sub(70, 22, 2.6, 0)],
      lufs=-5.5, seconds=5.6, space='cathedral', over=.5)
# the little sun comes down: brighter and shorter
sound(G + 'sunburst', [
    S('explosion/huge', 1, 0, .02, cut=[0, 2.6], fade_out=1.5), S('explosion/near', -4, 0, 0), S('thunder/crack', 1, -2, 0, seed=2, cut=[.12, 1.8], fade_out=1.2), S('fire/whoosh', -3, 0, .02), S('glass/break', -7, -8, .04), S('fire/large', 2, -4, .2, cut=[4, 7.4], fade_out=2),
    *chord('note/hand_bell', (-5, 2, 7), -12, .05, .03, cut=[0, 3], fade_out=2), S('break/rock', -2, -9, .7, scatter=dict(rate=9, rate_to=2, dur=2, pitch=6, gain=8)), sub(85, 28, 1.6, -1)],
      lufs=-6, seconds=4.0, space='hall', over=.45)
# a burning rock on its way: it lands at 1.3 s
sound(G + 'falling', *[[
    S('fire/whoosh', -5 + s, -1, reverse=True, cut=[.05, 1.3], fade_in=.8, ends=1.3), S('fire/large', 2 + s, -3, 0, cut=[3.8, 5.2], fade_in=.9, fade_out=.05), S('rocket/launch', 1 + s, -6, 0, cut=[.8, 2.2], fade_in=.9, fade_out=.05, glide=-7), S('whoosh/low', 2, -3, ends=1.3, cut=[.05, .9], fade_in=.5)] for s in (0, 2)],
    lufs=-11, seconds=1.32, fade=.05)
# the great bird beats its wings three times as it turns, and calls once
sound(G + 'wings', [
    S('wings/flap', -13, 0, .02, cut=[0, .3], events=dict(count=3, gap=.42, softer=-1.5)), S('whoosh_big/gust', -4, -2, 0, cut=[.2, 1.0], fade_out=.3, events=dict(count=3, gap=.42)), S('fire/whoosh', -1, -3, .02, cut=[.08, .6], fade_out=.2, events=dict(count=3, gap=.42)),
    S('fire/large', 0, -7, 0, cut=[4, 5.6], fade_in=.2, fade_out=.4), S('crow/caw', -9, -8, .55, cut=[.05, .5], fade_out=.2, bend=[[0, 2], [.4, -3]])],
      lufs=-9, seconds=1.6, space='hall')
# it crosses the arena in .7 s, over the head of whoever stands there
sound(G + 'crossing', [
    S('rocket/launch', 0, -1, 0, cut=[.7, 2.4], fade_in=.25, fade_out=.9, glide=-10), S('fire/whoosh', -6, 0, .1, cut=[.05, 1.5], fade_out=.6), S('whoosh_big/gust', -7, -1, .08, cut=[.1, 1.3], fade_out=.5), S('parrot/squawk', -6, -5, .02, cut=[.55, 1.05], fade_out=.2, bend=[[0, 4], [.5, -7]]),
    S('explosion/small', -8, -3, .12, events=dict(count=6, gap=.1, softer=1)), S('break/rock', -5, -7, .2, events=dict(count=6, gap=.1, softer=1)), S('fire/large', -1, -5, .4, cut=[3.8, 6], fade_in=.3, fade_out=1.4), sub(85, 34, .9, -4, .1)],
      lufs=-7, seconds=2.4, space='hall')
# his fire runs over the ground in a ring
sound(G + 'ring', [
    S('fire/whoosh', -3, 0, 0, cut=[.05, 1.6], fade_out=.8), S('fire/large', 1, -2, .05, cut=[4.2, 6], fade_in=.1, fade_out=1.2, glide=-5), S('whoosh/low', 0, -2, 0, cut=[.05, .9], fade_out=.4), S('explosion/near', -7, -5, 0), sub(90, 36, .7, -5)],
      lufs=-9, seconds=1.9, space='hall')
# his own brand on him: the armour runs down him
sound(G + 'melt', [
    S('anvil/strike', -7, 0, 0), S('hit/metal', -10, -2, .01), S('water/sizzle', -7, -1, .08, fade_out=.8), S('pan/sizzle', -5, -6, .15, cut=[.2, 1.8], fade_out=1.2), S('lion/roar', -5, -3, .08, seed=2, cut=[.08, 1.4], fade_out=.7), S('note/church_bell', -9, -7, 0, cut=[0, 2], fade_out=1.6), S('explosion/near', -6, -5, 0), sub(100, 38, .6, -5)],
      lufs=-7.5, seconds=2.6, space='hall')
# blue, he is born again: the coal cracks, and a bird cries out of the lion
sound(G + 'reborn', [
    S('lion/roar', -3, 0, .05, seed=1, cut=[.08, 1.7], fade_out=.7), S('parrot/squawk', -7, -3, .1, cut=[.55, 1.05], fade_out=.2, bend=[[0, 3], [.6, -3]]), S('elephant/trumpet', -2, -4, .08, seed=2, cut=[.02, 1.1], fade_out=.6), S('explosion/huge', -1, -1, 0, cut=[0, 2.6], fade_out=1.4), S('glass/break', -6, -6, 0),
    S('fire/whoosh', 1, -1, 0), S('fire/large', 4, -3, .1, cut=[3.8, 7.4], fade_in=.2, fade_out=2.2), *chord('note/hand_bell', (-8, -1, 4, 11), -12, .1, .09, cut=[0, 4], fade_out=2.5), sub(90, 32, 1.1, -3)],
      lufs=-6, seconds=4.2, space='hall', over=.35)
# and in the end a star: a choir of metal under three throats
sound(G + 'dawn', [
    S('lion/roar', -8, 0, .05, seed=1, cut=[.08, 1.7], fade_out=.7), S('lion/roar', -2, -3, .07, seed=2, cut=[.08, 1.6], fade_out=.8), S('elephant/trumpet', -10, -3, .05, seed=2, cut=[.02, 1.1], fade_out=.6), S('explosion/huge', -4, 0, 0, cut=[0, 3], fade_out=1.6), S('thunder/crack', -3, -3, 0, seed=1, cut=[.12, 2.2], fade_out=1.4),
    S('fire/whoosh', -6, -1, 0), S('fire/large', 1, -4, .1, cut=[3.6, 7.8], fade_in=.2, fade_out=3), *chord('note/singing_bowl', (-12, -5, 4), -8, .05, .12, cut=[0, 4], fade_out=3), S('note/church_bell', -12, -7, 0, cut=[0, 4], fade_out=3), sub(75, 26, 1.8, -1)],
      lufs=-5.5, seconds=5.2, space='cathedral', over=.4)
# put out: the stone ticks as it cools, and a heart under it comes back, faster and faster, until 5.4 s
sound(G + 'ember', [
    S('water/sizzle', -10, -4, 0, fade_out=1), S('pan/sizzle', -12, -9, .3, cut=[.2, 2.2], fade_out=1.8), S('break/rock', 3, -12, .5, scatter=dict(rate=4, rate_to=2, dur=3.6, pitch=8, gain=8)), S('heart/beat', -4, 0, .6, cut=[0, .32], events=dict(count=11, gap=.8, faster=.88, softer=-1.4)),
    S('fire/camp', 0, -6, 1.6, cut=[6, 9.8], fade_in=2.4, fade_out=.05), S('fire/whoosh', -5, -2, reverse=True, cut=[.1, 1.3], fade_in=1, ends=5.45), S('lion/roar', -9, -9, cut=[.2, .9], fade_in=.6, ends=5.4)],
      lufs=-11, seconds=5.5, space='hall', fade=.05)
# the great burst he dies in, and the bird that leaves him
sound(G + 'farewell', [
    S('explosion/huge', -2, 0, 0, cut=[0, 3], fade_out=1.6), S('explosion/near', -5, 0, 0), S('thunder/crack', -2, -4, 0, seed=1, cut=[.12, 2.2], fade_out=1.4), S('fire/whoosh', -5, 0, .02), S('parrot/squawk', -5, -1, .5, cut=[.55, 1.05], fade_out=.2, bend=[[0, 4], [.6, -4]]), S('elephant/trumpet', 2, -5, .55, seed=2, cut=[.05, 1.0], fade_out=.6),
    S('wings/flap', -12, -4, .9, cut=[0, .3], events=dict(count=6, gap=.5, softer=1.5)), S('fire/large', 1, -5, .3, cut=[3.8, 7.6], fade_in=.3, fade_out=3), *chord('note/hand_bell', (-12, -5, 4), -9, .5, .2, cut=[0, 4], fade_out=3), sub(80, 28, 1.6, -2)],
      lufs=-6, seconds=6.0, space='cathedral', over=.4)
# he burns, for as long as he does
sound(G + 'burning', [
    S('fire/large', -3, 0, 0, cut=[2.4, 8.6]), S('fire/camp', -2, -4, 0, cut=[5, 11.5]), S('cat/purr', -10, -7, 0, cut=[0, 1.4], events=dict(count=3, gap=1.9))],
      lufs=-16, seconds=4.6, loop=1.2)
# the brand on its way: a coin that spins
sound(G + 'brand', [
    S('note/singing_bowl', -5, -3, 0, cut=[0, 3], fade_in=.2), S('fire/large', 5, -1, 0, cut=[4, 7.5]), S('whoosh_big/gust', 5, -3, 0, cut=[.2, .5], fade_in=.1, fade_out=.1, events=dict(count=14, gap=.18))],
      lufs=-13, seconds=1.8, loop=.7)

sound(M + 'idle',
      [S('lion/roar', -9, 0, 0, seed=1, cut=[.5, 1.4], fade_in=.25, fade_out=.5), S('cat/purr', -8, -5, 0, cut=[0, 1.4], fade_out=.6), S('fire/large', 0, -7, 0, cut=[3.9, 6], fade_in=.3, fade_out=1)],
      [S('bear/growl', -7, 0, 0, cut=[2.9, 3.9], fade_in=.2, fade_out=.5), S('fire/whoosh', -8, -6, .1, cut=[.05, 1.1], fade_out=.6), S('fire/camp', 0, -8, 0, cut=[9, 11], fade_out=.8)],
      lufs=-12, seconds=2.4, space='hall')
sound(M + 'attack', [
    S('lion/roar', -4, 0, 0, seed=2, cut=[.08, 1.0], fade_out=.4), S('elephant/trumpet', -8, -7, .02, seed=2, cut=[.05, .6], fade_out=.3), S('fire/whoosh', -2, -3, 0, cut=[.05, 1.3], fade_out=.6)],
      lufs=-8.5, seconds=1.7, space='hall')
sound(M + 'hit', *[[
    S('break/rock', -4, -2, 0, seed=s), S('lion/roar', -s, 0, .02, seed=s, cut=[.1 + .3 * (s - 1), .4 + .3 * (s - 1)], fade_out=.15), S('fire/whoosh', 3, -5, 0, cut=[.08, .5], fade_out=.2), S('punch/body', -4, -3, 0, seed=s)] for s in (1, 2, 3)],
    lufs=-11, seconds=.75)
sound(M + 'death', [
    S('lion/roar', -6, 0, 0, seed=1, glide=-12), S('elephant/trumpet', -10, -6, .1, glide=-16), S('fire/whoosh', -5, -2, 0), S('water/sizzle', -8, -8, .6, fade_out=.8), S('explosion/far', -3, -6, 0, seed=1, fade_out=1)],
      lufs=-8, seconds=2.9, space='hall')

main()
