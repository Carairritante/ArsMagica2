#!/usr/bin/env python3
"""The Lightning Guardian's sounds: claps of thunder, discharges, war drums and a lion. How, and what it needs: recorded.py."""
from recorded import S, air, chord, main, sound, sub

G, M = 'guardian/lightning/', 'mob/lightningguardian/'

CLAP = [.12, 3.0] # the recorded crack without what comes before it


def sparks(gain, at, dur, rate, to=None, pitch=0):
    """Discharges: short bits of a buzzing cable, a fly and a dead bulb, by the dozen."""
    more = dict(rate_to=to) if to else {}
    return [S('glitch/crush', pitch - 5, gain, at, cut=[0, .12], scatter=dict(rate=rate, dur=dur, pitch=7, gain=10, **more)),
            S('whip/crack', pitch + 4, gain - 2, at, cut=[.18, .26], fade_out=.03, scatter=dict(rate=rate * .7, dur=dur, pitch=6, gain=10, **({'rate_to': to * .7} if to else {})))]


sound(G + 'bolt', *[[
    S('thunder/crack', 2 - s, 0, 0, seed=s, cut=[(.16, .12, .2)[s], 3.0], fade_out=1.4), S('explosion/near', 0, -1, 0), S('whip/crack', -2, -1, 0, cut=[.19, .8], fade_out=.2), S('thunder/clap', -1, -4, 0, cut=[0, 2.6], fade_out=1.6), *sparks(-7, .03, .5, 30, 6), sub(95, 30, .9, -3)] for s in (0, 1, 2)],
    lufs=-7, seconds=2.9, space='hall', over=.4)
sound(G + 'drum', *[[
    S('timpani/hit', -5 - s, 0, 0, cut=[0, 1.4], fade_out=1.1), S('bass_drum/orchestral', -1, 0, 0, seed=s, cut=[0, 1.2], fade_out=.8), S('tom/floor', -4, -2, 0), S('hit/wood', -6, -6, 0), S('thunder/distant', 3, -9, .05, cut=[.2, 1.8], fade_out=1.2)] for s in (0, 1)],
    lufs=-9, seconds=1.7, space='hall', over=.6)
# it climbs until 1.7 s, and stops
sound(G + 'gather', [
    *sparks(-3, 0, 1.75, 5, 45), S('laser/beam', -12, -6, 0, dur=1.8, fade_in=1.2, fade_out=.04), S('riser/tension', 0, -5, cut=[1.0, 2.8], ends=1.8), S('thunder/crack', 0, 0, reverse=True, cut=[.2, 1.6], fade_in=1, ends=1.8), S('rise/breath', 2, -2, cut=[.1, 1.5], ends=1.8)],
      lufs=-9, seconds=1.85, fade=.04)
# the last blow is called: fourteen drums, faster and faster, a storm that grows, and nothing at 7.3 s
sound(G + 'judge', [
    S('bass_drum/orchestral', -1, 0, .3, cut=[0, .7], fade_out=.4, events=dict(count=14, gap=.75, faster=.945, softer=.5)), S('timpani/hit', -7, -2, .3, cut=[0, .7], fade_out=.4, events=dict(count=14, gap=.75, faster=.945, softer=.5)), S('hit/wood', -6, -8, .3, events=dict(count=14, gap=.75, faster=.945, softer=.6)), S('wind/gale', -2, -4, 0, cut=[12, 18.5], fade_in=5, fade_out=.04), S('thunder/distant', 0, -3, .2, cut=[0, 7], fade_in=2, fade_out=.3),
    S('swell/cymbal', -2, -4, cut=[0, 4.8], ends=7.3), S('riser/shepard', -7, -7, cut=[0, 3.6], ends=7.3), S('thunder/crack', -4, 0, reverse=True, cut=[.2, 1.8], fade_in=1.4, ends=7.3), S('roll/drum', 0, 0, cut=[.2, 4.8], ends=7.3), *sparks(-8, 2, 5.2, 3, 40)],
      lufs=-7.5, seconds=7.35, space='hall', over=.45, fade=.04)
sound(G + 'lift', [
    S('laser/beam', -14, -1, 0, dur=3, fade_in=.4, fade_out=.6), S('swell/air', 0, -2, 0, cut=[0, 3.1], fade_in=.2, fade_out=1), S('rumble/quake', 1, -2, 0, dur=3, fade_in=.3, fade_out=1), S('break/rock', -6, -4, .1, events=dict(count=5, gap=.5, loose=.6, softer=-.5)), *sparks(-7, .1, 2.6, 14), S('riser/air', -3, -7, 0)],
      lufs=-9, seconds=3.2)
# 1.75 s of current through whoever hangs there, worse and worse
sound(G + 'burn', [
    *sparks(0, 0, 1.7, 45, 75), S('laser/beam', -7, -3, 0, dur=1.75, fade_in=.1, fade_out=.04), S('fly/buzz', -5, -4, 0, cut=[.2, 1.6], fade_in=.05, fade_out=.1), S('rumble/quake', 3, -5, 0, dur=1.75, fade_in=.6, fade_out=.04), S('thunder/crack', 0, -2, reverse=True, cut=[.2, 1.3], fade_in=.8, ends=1.75)],
      lufs=-10, seconds=1.77, fade=.04)
# thrown down: the air first, the crack that lets go over it
sound(G + 'throw', [
    S('whoosh_big/jet', -1, 0, 0, cut=[.35, 1.2], fade_out=.3), S('whip/crack', -4, 0, .02, cut=[.19, .8], fade_out=.3), S('pro_zip/down', -5, -5, 0), S('thunder/crack', 1, -4, .02, seed=1, cut=[.12, 1.0], fade_out=.6), *sparks(-6, 0, .6, 40, 8)],
      lufs=-9, seconds=1.0)
# .75 s: strokes of light drawn in the air, for the stamp of `rune`
sound(G + 'carve', [
    *sparks(-2, 0, .7, 25, 60, 3), S('whoosh_fast/tight', 4, -2, 0, cut=[0, .3]), S('whoosh_fast/tight', 6, -2, .2, cut=[0, .3]), S('whoosh_fast/tight', 8, -1, .4, cut=[0, .3]), S('note/hand_bell', 2, -9, 0, cut=[0, .7], fade_out=.4), S('note/hand_bell', 5, -9, .2, cut=[0, .5], fade_out=.3), S('note/hand_bell', 9, -9, .4, cut=[0, .35], fade_out=.2), S('laser/beam', -4, -7, 0, dur=.75, fade_in=.6, fade_out=.03)],
      lufs=-11, seconds=.77, fade=.04)
# half a second of warning
sound(G + 'mark', *[[
    *sparks(-8, 0, .2, 14, 30, 2 + s), *sparks(-1, .2, .3, 40, 70, 2 + s), S('pro_zip/up', -7 + 2 * s, -5, .2), S('laser/beam', -5, -4, 0, dur=.5, fade_in=.45, fade_out=.03)] for s in (0, 1)],
    lufs=-13, seconds=.55, fade=.04)
sound(G + 'ring', [
    S('explosion/far', -2, 0, 0, seed=1, fade_out=1), S('thunder/crack', 0, -1, 0, seed=1, cut=CLAP, fade_out=1.6), S('whoosh_big/jet', -4, 0, 0, cut=[.35, 1.36]), S('hit/metal', -8, -4, 0), S('note/church_bell', -4, -8, 0, cut=[0, 1.8], fade_out=1.4), *sparks(-6, .05, 1.6, 30, 8), sub(90, 30, 1, -3)],
      lufs=-8, seconds=2.4, space='hall')
# it grows until 3.3 s; its drums and its roar have their own sounds
sound(G + 'rise', [
    S('thunder/distant', 0, -1, 0, cut=[0, 5.4], fade_in=.4, fade_out=1.6), S('wind/gale', -2, -5, 0, cut=[14.5, 17.6], fade_in=2, fade_out=.1), *sparks(-5, .4, 2.9, 3, 40), S('riser/tension', 0, -6, ends=3.3), S('thunder/crack', -2, 0, reverse=True, cut=[.2, 1.5], fade_in=1.1, ends=3.3), S('rise/breath', 1, -2, cut=[.2, 1.5], ends=3.3), S('thunder/clap', -3, 0, 3.3, cut=[0, 2.3], fade_out=1.6), S('explosion/far', -3, -2, 3.3, seed=1)],
      lufs=-8.5, seconds=5.8, space='hall')
sound(G + 'roar', [
    S('lion/roar', -4, 0, .02, seed=2, cut=[.08, 1.7], fade_out=.6), S('lion/roar', -9, -1, .05, seed=1, cut=[.08, 1.6], fade_out=.8), S('elephant/trumpet', -10, -3, .05, seed=1, cut=[.02, 1.1], fade_out=.6), S('scream/person', -10, -9, .1, cut=[.2, 1.1], fade_out=.8, lowpass=3600), S('thunder/clap', -2, -2, 0, cut=[0, 4], fade_out=2), S('thunder/crack', 0, -2, 0, seed=1, cut=CLAP, fade_out=1.4), *sparks(-9, .1, 2.6, 22, 5)],
      lufs=-6.5, seconds=4.6, space='hall', over=.3)
sound(G + 'rune', [
    S('stamp/press', -5, 0, 0), S('note/hand_bell', -5, -6, 0, cut=[0, 1.4], fade_out=1.1), *sparks(-1, 0, .9, 40, 8), S('laser/beam', -9, -8, 0, dur=1.1, fade_out=.8), S('explosion/small', -7, -2, 0)],
      lufs=-10, seconds=1.5)
# the current finds the ground and dies
sound(G + 'short', [
    S('bulb/burst', -4, 0, 0), S('explosion/near', -1, -1, 0), *sparks(0, 0, 1.4, 60, 5), S('power_down/synth', -10, -5, .05), S('laser/beam', -12, -5, 0, dur=1.2, fade_out=1), S('water/sizzle', -5, -6, .2, fade_out=.6), S('lion/roar', -4, -5, .05, seed=2, cut=[.2, 1.0], fade_out=.5)],
      lufs=-9, seconds=2.2)
# what is left in him while he is open: it jumps, it stops, it jumps again
sound(G + 'fizz', [
    *sparks(-1, 0, .35, 40, 12), *sparks(-3, .5, .2, 35, 15, 2), *sparks(-2, .82, .4, 45, 6, -2), S('water/sizzle', -7, -8, 0, fade_in=.1, fade_out=.5), S('bulb/burst', -7, -7, .5), S('laser/beam', -13, -8, 0, dur=1.2, fade_in=.05, fade_out=.8)],
      lufs=-14, seconds=1.4)
# one great clap and its long echo
sound(G + 'spear', [
    S('explosion/huge', -2, 0, 0, cut=[0, 3.8], fade_out=2), S('thunder/crack', -3, 1, 0, seed=1, cut=[.12, 4.4], fade_out=2.6), S('thunder/clap', -4, 0, 0, cut=[0, 5], fade_out=2.6), S('explosion/near', -1, 0, 0), S('whip/crack', -5, -1, 0, cut=[.19, .9], fade_out=.3), S('explosion/far', -5, -2, .6, cut=[0, 3.4], fade_out=1.6), *sparks(-7, .05, 1.6, 50, 8), S('break/rock', -5, -5, .3, events=dict(count=5, gap=.3, softer=-2, loose=.6)), sub(70, 26, 2, -1)],
      lufs=-6, seconds=5.8, space='hall', over=.45)
# it grows for 3.7 s, until the first discharge
sound(G + 'static', [
    *sparks(-1, 0, 3.6, 5, 55), S('laser/beam', -12, -4, 0, dur=3.7, fade_in=3, fade_out=.04), S('fly/buzz', -9, -7, 0, cut=[.2, 2.4], fade_in=1.5, fade_out=.2), S('rumble/quake', 0, -6, 0, dur=3.7, fade_in=3, fade_out=.04), S('riser/shepard', -1, -6, cut=[0, 3.5], ends=3.7), S('thunder/crack', -2, -1, reverse=True, cut=[.2, 1.6], fade_in=1.1, ends=3.7)],
      lufs=-9, seconds=3.72, fade=.04)
# the breath before each of the later ones: .65 s
sound(G + 'surge', [
    *sparks(-2, 0, .62, 30, 80), S('thunder/crack', 2, 0, reverse=True, cut=[.2, .95], fade_in=.4, ends=.65), S('laser/beam', -8, -4, 0, dur=.65, fade_in=.55, fade_out=.03), S('rise/breath', 4, -4, cut=[.4, 1.4], ends=.65)],
      lufs=-10, seconds=.67, fade=.03)
# a zip, and the clap .12 s after it
sound(G + 'step', *[[
    S('whoosh_fast/tight', 2, -1, 0, cut=[0, .3]), S('pro_zip/down', -3, -7, 0), S('thunder/crack', 3 - s, 0, .12, seed=1, cut=[.12, 1.8], fade_out=1), S('explosion/near', 1, -1, .12), S('whip/crack', 0, -1, .12, cut=[.19, .7], fade_out=.2), *sparks(-7, .12, .7, 36, 6), sub(110, 36, .5, -4, .12)] for s in (0, 2)],
    lufs=-8.5, seconds=1.7)
# the storm leaves him until 5.6 s, a breath from 4.5 s; then one last clap far away
sound(G + 'dying', [
    S('lion/roar', -7, 0, .03, seed=1, glide=-12), S('elephant/trumpet', -10, -4, .05, glide=-14), S('thunder/clap', -2, -1, 0, cut=[0, 5], fade_out=1.5), *sparks(-4, .1, 5.3, 8, 45), S('bass_drum/orchestral', -2, -1, 1.2, cut=[0, .8], fade_out=.5, events=dict(count=5, gap=.85, faster=.9)),
    S('rise/breath', 0, -1, cut=[.2, 1.5], ends=5.6), S('thunder/crack', -2, 0, reverse=True, cut=[.2, 1.5], fade_in=1.1, ends=5.6), S('explosion/huge', -2, 2, 5.6, cut=[0, 2.4], fade_out=1.6), S('thunder/crack', -2, 2, 5.6, seed=1, cut=CLAP, fade_out=2)],
      lufs=-7, seconds=8.4, space='hall')

sound(M + 'idle',
      [S('lion/roar', -9, 0, 0, seed=2, cut=[.4, 1.2], fade_in=.25, fade_out=.5), *sparks(-6, .1, 1.3, 14), S('thunder/distant', 2, -7, 0, cut=[.2, 2.2], fade_in=.2, fade_out=1)],
      [S('bear/growl', -6, 0, 0, cut=[2.9, 3.8], fade_in=.2, fade_out=.5), *sparks(-5, 0, 1.2, 20, 6), S('timpani/hit', -9, -6, .1, cut=[0, 1.2], fade_out=.9)],
      lufs=-12, seconds=2.0, space='hall')
sound(M + 'hit', *[[
    S('punch/body', -3, -1, 0, seed=s), S('lion/roar', 1 - s, 0, .02, seed=s, cut=[.1 + .3 * (s - 1), .4 + .3 * (s - 1)], fade_out=.15), S('bulb/burst', -3, -5, 0), *sparks(-3, 0, .4, 40, 10)] for s in (1, 2, 3)],
    lufs=-11, seconds=.8)
sound(M + 'death', [
    S('lion/roar', -6, 0, 0, seed=2, glide=-12), S('elephant/trumpet', -9, -5, .1, seed=2, glide=-15), S('thunder/crack', -1, -2, .1, seed=1, cut=CLAP, fade_out=1.6), *sparks(-6, .1, 2, 30, 4)],
      lufs=-7.5, seconds=3.2, space='hall')

main()
