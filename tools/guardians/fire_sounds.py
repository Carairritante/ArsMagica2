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
