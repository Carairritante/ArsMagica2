#!/usr/bin/env python3
"""The sounds of the fight against Orathion: what his hands, his Laws and his spells do on the disc. The same rules as in
orathion_sounds.py (gold that groans, one bell, no voice), but shorter and drier: many of them are heard one over another, and a
warning must be told from a blow with the eyes closed. A warning grows and stops; a blow starts at full force. Seconds in the
comments are ticks of OrathionAttacks / 20: change them only together with it. How, and what it needs: recorded.py."""
from recorded import S, air, chord, main, sound, sub

O = 'orathion/fight/'
HALL = dict(space='hall')
WIDE = dict(wide=True, space='cathedral')

# ================================================================ his hands

# the closed hand comes down and lands at 1.6 s, where fist_hit starts
sound(O + 'fist_fall', [
    S('whoosh_big/deep', -9, -3, .1), S('gate/metal', -13, -7, 0, cut=[.56, 1.5], fade_in=.3, fade_out=.4), S('rocket/launch', -7, 0, 0, cut=[.5, 2.0], level=[[0, -20], [1.0, -8], [1.55, 3]], fade_out=.05), S('pass/jet', -9, -2, cut=[.6, 1.6], ends=1.6, fade_in=.8, fade_out=.04), S('wind/gale', -4, -4, 0, cut=[1, 2.6], level=[[0, -16], [1.55, 2]], fade_out=.04), S('cymbal/reverse', -7, -6, cut=[.3, 1.5], ends=1.6)],
      lufs=-13, seconds=1.6, fade=.04, **HALL)
sound(O + 'fist_hit', *[[
    S('explosion/huge', -9, 2, 0, cut=[0, 2.2], fade_out=1.4), S('explosion/near', -8 - s, 2, 0), S('boom/door', -11, 0, 0), S('gong/hit', -13 + 2 * s, -6, 0, cut=[0, 2], fade_out=1.5), S('dumbbell/place', -10, 0, 0), S('break/rock', -10 - 2 * s, 0, .05, events=dict(count=6, gap=.16, loose=.5, softer=-1.6)), S('hail/car', -8, -7, .3, cut=[0, 1.4], fade_in=.1, fade_out=1.1), S('knuckles/crack', -11, -5, .5, cut=[0, .6], fade_out=.2), sub(92, 26, 1.3, 1)] for s in (0, 1)],
      lufs=-7.5, seconds=2.6, over=.5, fade=.8, **HALL)
# an open palm ploughs the disc from side to side: it takes hold at .2 s and leaves the edge at 1.9 s
sound(O + 'sweep', [
    S('whoosh_big/gust', -8, -2, 0), S('slide/panel', -12, 0, .15, events=dict(count=5, gap=.36, loose=.2)), S('slide/sweep', -10, 1, .15, cut=[0, 1.7], fade_out=.2), S('gate/metal', -7, -1, .2, cut=[.56, 2.2], fade_in=.08, fade_out=.3), S('break/rock', -7, 0, .2, events=dict(count=9, gap=.19, loose=.4)), S('sword/draw', -11, -5, .25, cut=[.05, 1.2], fade_out=.4), S('rumble/quake', -4, 0, .1, dur=1.8, fade_in=.2, fade_out=.3), S('pass/flyby', -8, -1, .1, cut=[.4, 2.1], fade_in=.3, fade_out=.4), S('fire/whoosh', -7, -7, .3, cut=[.05, 1.2], fade_out=.6)],
      lufs=-9, seconds=2.4, over=.4, fade=.5, **HALL)
# the fingers close on whoever is still inside
sound(O + 'crush', [
    S('leather/grab', -11, 1, 0, events=dict(count=3, gap=.08)), S('knuckles/crack', -9, 2, .02, cut=[0, .6], fade_out=.2), S('gate/metal', -10, 0, .05, cut=[1.2, 2.2], fade_out=.5), S('dumbbell/place', -9, 1, .12), S('explosion/near', -7, 1, .12), S('break/rock', -11, -2, .14, events=dict(count=3, gap=.12, softer=-3)), sub(100, 32, .9, 0, .12)],
      lufs=-8.5, seconds=1.7, over=.45, **HALL)
# the disc opens under somebody and something comes up; it is through at .8 s, where passage_burst starts
sound(O + 'passage_open', [
    S('ice/crack', -10, 1, 0, seed=1, cut=[0, .7], fade_out=.1), S('cloth/tear', -12, -1, .05, cut=[.36, .9], fade_out=.1), S('break/rock', -10, -2, 0, events=dict(count=4, gap=.18, faster=.85, softer=2)), S('rumble/quake', -5, 0, 0, dur=.8, level=[[0, -14], [.76, 3]], fade_out=.03), S('rocket/launch', -9, 0, 0, cut=[.6, 1.5], level=[[0, -14], [.76, 3]], fade_out=.03), S('impact/suck', -6, 0, .3)],
      lufs=-11, seconds=.8, fade=.03, **HALL)
sound(O + 'passage_burst', [
    S('explosion/huge', -5, 1, 0, cut=[0, 1.8], fade_out=1.2), S('explosion/near', -5, 2, 0), S('break/rock', -8, 2, .02, events=dict(count=8, gap=.1, loose=.6, softer=-1.4)), S('heavy_drop/floor', -7, -3, .45, cut=[0, .6], fade_out=.3, events=dict(count=5, gap=.22, loose=.6, softer=-2)), S('whoosh_big/thump_deep', -5, -1, 0), S('gate/metal', -11, -5, .1, cut=[.56, 1.5], fade_out=.7), sub(58, 115, .5, -1), sub(80, 28, 1, 0, .1)],
      lufs=-8, seconds=2.2, over=.45, fade=.7, **HALL)

# ================================================================ the planets: heard every nine ticks, so they are light

# it is on the ground at 2.0 s
sound(O + 'planet_fall', *[[
    S('pass/jet', -6 - s, 0, cut=[.2, 1.6], ends=2.0, fade_in=1, fade_out=.04), S('fire/whoosh', -6, -2, 1.0, cut=[.05, 1], fade_in=.3, fade_out=.04), S('rocket/launch', -4 + s, -3, 0, cut=[.4, 2.2], level=[[0, -20], [1.95, 1]], fade_out=.04), S('riser/shepard', -6, -14, cut=[1.7, 3.7], ends=2.0)] for s in (0, 2)],
      lufs=-17, seconds=2.0, over=.25, fade=.04, **HALL)
sound(O + 'planet_land', *[[
    S('explosion/near', -5 - s, 2, 0, seed=s), S('explosion/huge', -4 - s, -2, 0, cut=[0, 1.2], fade_out=.9), S('break/rock', -6 - 2 * s, 0, .03, seed=s, events=dict(count=5, gap=.1, loose=.5, softer=-2)), S('fire/whoosh', -8, -5, .05, cut=[.05, .8], fade_out=.5), S('hail/car', -4, -10, .2, cut=[0, 1], fade_out=.8), sub(105, 34, .7, 0)] for s in (0, 1, 2)],
      lufs=-10.5, seconds=1.4, over=.4, fade=.5, **HALL)

# ================================================================ what he looks at

# the light gathers in his eyes and opens at 1.3 s: `gaze` goes on from there
sound(O + 'gaze_charge', [
    S('laser/beam', -5, -6, 0, dur=1.3, level=[[0, -18], [1.25, 0]], fade_out=.03), S('rise/breath', 0, 0, cut=[.3, 1.5], ends=1.3), S('note/wine_glass', -5, -5, 0, cut=[0, 1.3], fade_in=.6, fade_out=.03, bend=[[0, -4], [1.3, 3]]), S('cymbal/reverse', -2, -5, cut=[.3, 1.5], ends=1.3), S('fire/large', -2, 0, 1.3, cut=[.3, 1.6], fade_out=1), S('explosion/near', -5, 0, 1.3), S('laser/beam', -12, -3, 1.3, dur=1, fade_out=.8), sub(110, 48, .6, -3, 1.3)],
      lufs=-10.5, seconds=2.4, over=.35, fade=.7, **WIDE)
sound(O + 'gaze', [
    S('laser/beam', -12, 0, 0, dur=5, fade_in=.05, fade_out=.05), S('laser/beam', -19, -2, 0, dur=5, fade_in=.05, fade_out=.05, pan=.3), S('fire/large', -4, 1, 0, cut=[0, 5]), S('note/singing_bowl', -10, -8, 0, cut=[.2, 4], fade_in=.5, fade_out=1.5), S('break/rock', -8, -8, .2, events=dict(count=9, gap=.5, loose=.6), pan=-.3), S('hail/car', -10, -12, 0, cut=[0, 4], pan=.4)],
      lufs=-14, seconds=3.4, over=.4, loop=1, **WIDE)
sound(O + 'gaze_end', [
    S('power_down/synth', -9, -6, 0, cut=[0, 1], fade_out=.4), S('downlifter/tape', -5, -3, 0, cut=[0, 1], fade_out=.4), S('fire/whoosh', -7, 0, 0, cut=[.05, 1], fade_out=.6), S('ice/crack', -6, -5, .15, cut=[0, .6], fade_out=.3), S('gate/metal', -14, -7, .1, cut=[.56, 1.2], fade_out=.6)],
      lufs=-14, seconds=1.4, over=.3, **HALL)

# ================================================================ the Full Stop

# everything goes in, for as long as it is open: OrathionSounds.loop, each second faster and louder
sound(O + 'stop', [
    S('wind/open', -7, 0, 0, cut=[0, 7]), S('rocket/launch', -14, 0, 0, cut=[1, 6]), S('swell/gong', -14, -5, 0, cut=[.5, 4.4], fade_in=2, fade_out=2), S('note/singing_bowl', -17, -5, 1.5, cut=[.2, 5], fade_in=1.5, fade_out=2, pan=-.4), S('rumble/quake', -9, 0, 0, dur=2, events=dict(count=5, gap=1.4), fade_in=.4, fade_out=.4), S('break/rock', -10, -9, .3, reverse=True, events=dict(count=8, gap=.7, loose=.6), pan=.4), S('heart/beat', -7, -2, .2, cut=[0, .75], events=dict(count=6, gap=1.1))],
      lufs=-13, seconds=5.5, over=.5, loop=1.4, **WIDE)
# they close it: it is drawn to a point at .35 s and only a bell is left
sound(O + 'stop_shut', [
    S('cymbal/reverse', 0, -2, cut=[.9, 1.5], ends=.35), S('impact/suck', -3, 0, 0), S('glass/break', -6, 2, .35), S('ice/crack', -5, 0, .35, seed=1, cut=[0, .8], fade_out=.3), S('explosion/near', -5, 0, .35), S('note/tubular_bell', -12, 1, .37, cut=[0, 3], fade_out=2.3), S('note/tubular_bell', 0, -4, .39, cut=[0, 2.6], fade_out=2), *chord('note/hand_bell', (-5, 0, 7, 12), -5, .5, .07, cut=[0, 2], fade_out=1.7), sub(120, 45, .8, -3, .35)],
      lufs=-9, seconds=3.4, over=.3, fade=1, **WIDE)
# they do not: a held breath of .3 s, and all of it comes back out
sound(O + 'stop_burst', [
    S('impact/suck', -8, 1, 0, cut=[0, .3]), S('explosion/huge', -11, 3, .3), S('explosion/huge', -4, 1, .32, cut=[0, 2.4], fade_out=1.6, pan=.3), S('thunder/crack', -8, 0, .3, seed=1, cut=[.12, 3], fade_out=1.8, pan=-.3), S('braam/brass', -12, -3, .3, cut=[.45, 2.8], fade_out=1.8), S('gong/hit', -15, -2, .3, cut=[0, 4], fade_out=2.6), S('glass/break', -10, -4, .33), S('wind/gale', -6, -5, .5, cut=[1, 3.4], fade_in=.1, fade_out=1.8), sub(64, 22, 3, 2, .3)],
      lufs=-6.5, seconds=4.6, over=.55, fade=1.4, **WIDE)

# ================================================================ the Laws: a seal stamped on the air at .35 s, and what it takes away

STAMP = [S('cymbal/reverse', -5, -3, cut=[.8, 1.5], ends=.35), S('boom/door', -10, 1, .35), S('gong/hit', -10, -3, .35, cut=[0, 2.4], fade_out=1.8), S('book/shut', -9, 0, .35), S('note/tubular_bell', -12, 0, .36, cut=[0, 2.6], fade_out=2), sub(80, 30, 1, -2, .35)]
# Silence: the rest of the sound is cut off, as with a hand over it
sound(O + 'law1', [*STAMP, S('crowd/cheer', -10, -7, .35, cut=[.3, 1.0], fade_out=.03, lowpass=2200), S('swell/gong', -2, -4, cut=[1, 2], ends=1.05, fade_out=.02), S('gasp/breath', -8, 0, 1.05, reverse=True, cut=[0, .5], fade_out=.1)],
      lufs=-9.5, seconds=2.8, over=.35, fade=1, **WIDE)
# Weight: it goes on falling
sound(O + 'law2', [*STAMP, S('dumbbell/place', -12, 2, .36, events=dict(count=3, gap=.34, softer=1)), S('gate/metal', -16, 0, .4, cut=[.56, 2], fade_out=1), S('downlifter/tape', -9, -2, .4), S('rumble/quake', -9, 1, .4, dur=2, fade_out=1)],
      lufs=-9, seconds=2.8, over=.5, fade=1, **WIDE)
# Mirror: the bell is heard again, turned round
sound(O + 'law3', [*STAMP, S('glass/tap', -2, -1, .4, cut=[0, .5], events=dict(count=7, gap=.13, faster=.95, softer=-1)), S('note/tubular_bell', -5, -3, reverse=True, cut=[0, 1], ends=1.7, fade_in=.6), S('note/wine_glass', 0, -4, .5, cut=[0, 2], fade_out=1.6), S('sword/draw', -3, -5, .4, cut=[.05, 1], fade_out=.5)],
      lufs=-9.5, seconds=2.8, over=.3, fade=1, **WIDE)
sound(O + 'law_break', [
    S('glass/break', -5, 1, 0), S('break/glass', -8, 0, .02, cut=[0, .8], fade_out=.4), S('ice/crack', -6, 0, 0, seed=2, cut=[0, .9], fade_out=.3), S('explosion/near', -5, -2, 0), S('note/tubular_bell', -7, -3, .02, cut=[0, 1.6], fade_out=1.3, bend=[[0, 0], [1.2, -4]]), S('shine/sweep', 0, -4, .1), *chord('note/hand_bell', (0, 7, 12), -6, .12, .06, cut=[0, 1.6], fade_out=1.4)],
      lufs=-10, seconds=2.2, over=.25, wide=True, **HALL)

# ================================================================ him and his

# a spell of his fails: the bell breaks and the hand falls on the disc at .75 s. This is the time to strike
sound(O + 'answered', [
    S('note/church_bell', -10, 0, 0, cut=[0, 1.6], fade_out=1.2, bend=[[0, 0], [1.4, -5]]), S('anvil/strike', -8, 0, 0), S('ice/crack', -9, 0, 0, seed=1, cut=[0, .8], fade_out=.2), S('gasp/breath', -14, 2, .15, fade_out=.3, lowpass=2600), S('gate/metal', -14, -3, .2, cut=[.56, 1.6], fade_out=.7), S('explosion/near', -8, 1, .75), S('dumbbell/place', -11, 1, .75), S('leather/grab', -11, -1, .78), sub(82, 28, 1, 0, .75), *chord('note/hand_bell', (0, 4, 7), -6, 1.0, .1, cut=[0, 1.6], fade_out=1.4)],
      lufs=-8.5, seconds=2.8, over=.4, fade=.9, **WIDE)
# threads of gold go down into the floor and pull something up
sound(O + 'echo_call', [
    S('sword/draw', -7, -3, 0, cut=[.05, 1.2], fade_out=.5), S('swing/creak', -12, -3, .05, cut=[.3, 1.2], fade_out=.4), S('chain/rattle', -9, -3, .1), S('rumble/quake', -6, 0, .1, dur=1.5, fade_in=.4, fade_out=.4), S('braam/hit', -9, -3, .8, fade_out=1), S('explosion/near', -8, 0, .8), *chord('note/tubular_bell', (-12, -9, -5), -3, .8, .16, cut=[0, 2.2], fade_out=1.8), S('cymbal/reverse', -4, -4, cut=[.7, 1.5], ends=.8)],
      lufs=-9.5, seconds=3.2, over=.4, fade=1, **WIDE)
# the thread is cut
sound(O + 'echo_gone', [
    S('whip/crack', -5, 0, 0, cut=[.19, .5]), S('glass/break', -8, 0, .02), S('chain/rattle', -6, -3, .1, cut=[0, .7], fade_out=.3), S('sigh/person', -9, 0, .15, fade_out=.5, lowpass=3000), S('explosion/near', -7, -2, 0), S('sparkle/magic', -4, -6, .2, cut=[0, 1.4], fade_out=1)],
      lufs=-10.5, seconds=2.0, over=.3, **HALL)
# ten bells, each lower, and then all of them: the last call
sound(O + 'all_ten', [
    *chord('note/tubular_bell', (0, -2, -3, -5, -7), -4, 0, .2, cut=[0, 1.6], fade_out=1.3), *chord('note/church_bell', (-8, -10, -12), -3, 1.0, .2, cut=[0, 2], fade_out=1.6), S('roll/timpani', -5, 0, cut=[2.6, 4.5], ends=1.9), S('explosion/huge', -8, 2, 1.9), S('braam/brass', -11, 0, 1.9, cut=[.45, 3], fade_out=2), S('gong/hit', -12, 0, 1.9, cut=[0, 4], fade_out=3)],
      lufs=-7.5, seconds=5.4, over=.5, fade=1.4, **WIDE)
# a player falls: the heart, twice, and nothing. A friend within three seconds of it is `risen`
sound(O + 'fallen', [
    S('land/concrete', -5, 0, 0), S('punch/body', -7, 0, 0, cut=[.06, .7]), S('sigh/person', -4, -3, .1, fade_out=.4, lowpass=3500), S('downlifter/tape', -4, -5, .1, cut=[0, 1], fade_out=.4), S('heart/beat', -4, 2, .7, cut=[0, .75], events=dict(count=2, gap=.9, softer=-5)), S('note/felt_piano', -12, -3, .2, cut=[0, 2], fade_out=1.6)],
      lufs=-12, seconds=2.6, over=.4, fade=.6, **HALL)
sound(O + 'risen', [
    S('heart/beat', -1, 1, 0, cut=[0, .75], events=dict(count=2, gap=.5, softer=2)), S('rise/breath', 2, 0, cut=[.5, 1.5], ends=.9), S('heal/glow', 0, -2, .2), *chord('note/harp', (-5, 0, 4, 7, 12), -3, .6, .07, cut=[0, 1.6], fade_out=1.3), S('magic/cast', 2, -2, .7, cut=[.1, 1.1]), S('bass_drum/orchestral', -2, -2, .9, cut=[0, 1], fade_out=.8)],
      lufs=-11.5, seconds=2.4, over=.2, **HALL)

# ================================================================ the name of a spell: his seal closes on the air, and one second of what is about to come

I = 'orathion/impact/'


def seal(gain=0):
    """The same for all six, so that it is known without looking: gold drawn, a bell cut short."""
    return [S('sword/draw', -7, gain - 3, 0, cut=[.05, 1], fade_out=.4), S('note/tubular_bell', -10, gain, .12, cut=[0, 1.4], fade_out=1.1), S('boom/door', -10, gain, .12)]


sound(I + 'storm', [*seal(), S('wind/gale', -3, 1, .1, cut=[1, 3.2], fade_in=.5, fade_out=1), S('thunder/roll', -3, 0, .3, cut=[0, 2], fade_out=1.2), S('cloth/flag', -4, -4, .3, seed=1, events=dict(count=3, gap=.4), pan=.4)],
      lufs=-12, seconds=2.6, over=.35, fade=.9, **WIDE)
sound(I + 'cut', [*seal(-2), S('sword/draw', 3, 1, .2, seed=1, cut=[.1, 1], fade_out=.6), S('swish/blade', -4, 1, .55), S('whip/crack', -4, -1, .6, cut=[.19, .5]), S('note/wine_glass', 2, -9, .2, cut=[0, 1.8], fade_in=.3, fade_out=1.2)],
      lufs=-12, seconds=2.2, over=.2, fade=.8, **WIDE)
sound(I + 'arsenal', [*seal(-2), S('sword/draw', 0, 0, .15, cut=[.05, .6], fade_out=.3, events=dict(count=7, gap=.17, faster=.92, loose=.3), pan=[-.7, .7]), S('chain/rattle', -5, -4, .3), S('anvil/strike', -5, -3, 1.3, cut=[0, .8], fade_out=.6)],
      lufs=-12, seconds=2.4, over=.25, fade=.8, **WIDE)
sound(I + 'grasp', [*seal(), S('gate/metal', -13, 0, .1, cut=[.56, 1.8], fade_in=.2, fade_out=.4), S('knuckles/crack', -11, 2, .5, cut=[0, .8], fade_out=.2), S('leather/grab', -11, 0, .9, events=dict(count=3, gap=.12)), S('explosion/near', -10, -2, 1.1)],
      lufs=-12, seconds=2.6, over=.4, fade=.9, **WIDE)
sound(I + 'passage', [*seal(-2), S('cloth/tear', -9, 1, .2, cut=[.36, 1.05], fade_out=.2), S('teleport/in', -7, 0, .5), S('wind/window', -6, -2, .3, cut=[1, 2.6], fade_in=.3, fade_out=.8), S('impact/suck', -5, 0, .4)],
      lufs=-12, seconds=2.2, over=.3, fade=.8, **WIDE)
sound(I + 'stop', [*seal(), S('gasp/breath', -14, 2, .2, reverse=True, lowpass=2600), S('impact/suck', -8, 1, .5), S('heart/beat', -8, 2, .9, cut=[0, .75]), S('swell/gong', -13, -4, .1, cut=[.6, 2.6], fade_in=.8, fade_out=1)],
      lufs=-12, seconds=2.6, over=.45, fade=1, **WIDE)
# they did something right: heard often, so small
sound(I + 'chime', [
    *chord('note/hand_bell', (2, 9), -1, 0, .06, cut=[0, 1.2], fade_out=1), S('note/crotales', -10, -10, .02, cut=[0, .8], fade_out=.6), S('shine/sweep', 2, -12, 0), S('page/turn', 3, -12, 0, cut=[0, .3], fade_out=.1)],
      lufs=-22, seconds=1.3, over=.05, fade=.4, **WIDE)
# what everybody hears of a fist, whoever it falls on
sound(I + 'fist', [
    S('explosion/huge', -9, 1, 0, cut=[0, 1.6], fade_out=1.2), S('boom/door', -10, 2, 0), S('break/rock', -10, 0, .03, events=dict(count=5, gap=.12, loose=.5, softer=-2)), S('gong/hit', -14, -6, 0, cut=[0, 1.4], fade_out=1.1), sub(88, 28, 1, 0)],
      lufs=-10, seconds=2.0, over=.5, fade=.8, **WIDE)

main()
