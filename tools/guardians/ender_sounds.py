#!/usr/bin/env python3
"""The Ender Guardian's sounds: beasts, thunder, blasts, cloth, stone and ice. How, and what it needs: recorded.py."""
from recorded import S, air, main, sound, sub

G, M = 'guardian/ender/', 'mob/enderguardian/'

# ---------------------------------------------------------------- his voice: a lion, an elephant and a scream in one throat. The game plays it slower still.

sound(M + 'roar', *[[
    S('lion/roar', -3, 0, .05, seed=s, cut=[.08, 1.6]), S('lion/roar', -8, -3, seed=s + 1, cut=[.08, 1.5]), S('elephant/trumpet', -9, -5, .10, seed=s), S('scream/person', -12, -10, .12, cut=[.1, .85], fade_out=.8, lowpass=3800),
    S('bear/growl', -4, -6, .2, cut=[2.9, 4.1], fade_out=.4), S('fire/whoosh', -3, -9, .1), S('thunder/roll', 0, -10, .1, cut=[.1, 2.6], fade_out=1)] for s in (1, 2)],
    lufs=-6.5, seconds=3.1, space='hall', over=.25)
sound(M + 'idle',
      [S('bear/growl', -7, 0, 0, cut=[2.8, 3.8], fade_in=.15, fade_out=.4), S('horse/neigh', -15, -7, .2, cut=[.3, .9], fade_in=.2, fade_out=.3, lowpass=3000), S('cat/purr', -7, -7, 0, cut=[0, 1.2], fade_out=.5)],
      [S('lion/roar', -10, 0, 0, seed=2, cut=[.45, 1.3], fade_in=.2, fade_out=.3), S('cat/hiss', -9, -10, .1), S('cat/purr', -5, -8, 0, cut=[.6, 1.9], fade_out=.5)],
      [S('elephant/trumpet', -17, 0, 0, seed=2, cut=[.05, .75], fade_in=.25, fade_out=.4, lowpass=2600), S('bear/growl', -9, -4, .1, cut=[3.5, 4.4], fade_in=.2, fade_out=.3)],
      lufs=-12, seconds=2.2, space='hall')
sound(M + 'attack', [S('lion/roar', -2, 0, 0, seed=1, cut=[.08, .6], fade_out=.2), S('elephant/trumpet', -6, -6, .02, cut=[.05, .5], fade_out=.2), S('whoosh/heavy', -3, -5, 0, cut=[.2, .7]), S('bear/growl', -3, -5, 0, cut=[3.0, 3.6], fade_out=.2)],
      lufs=-8, seconds=1.1)
sound(M + 'hit', *[[
    S('punch/body', -4, 0, 0, seed=s), S('lion/roar', 2 - s, -3, .02, seed=s, cut=[.1 + .3 * (s - 1), .4 + .3 * (s - 1)], fade_out=.12), S('ice/crack', -3, -9, 0, cut=[0, .35], fade_out=.1)] for s in (1, 2, 3)],
    lufs=-11, seconds=.7)
sound(M + 'death', [
    S('lion/roar', -4, 0, 0, seed=2, glide=-13), S('elephant/trumpet', -8, -4, .1, seed=2, glide=-18), S('scream/person', -10, -8, .15, glide=-20, lowpass=3500),
    S('gong/hit', -7, -8, .1, cut=[0, 2.8], fade_out=2), S('thunder/crack', -4, -5, 0, seed=2, cut=[.1, 3], fade_out=2)],
      lufs=-7.5, seconds=4.4, space='cathedral')
sound(M + 'flap', *[[
    S('cloth/flag', -7, 0, 0, seed=s, cut=[.1, .75], fade_out=.2), S('whoosh_big/cape', -3, 0, 0, cut=[.1, 1]), S('wings/flap', -12, -7, .1, seed=s, cut=[0, .3], fade_out=.2)] for s in (0, 1)],
    lufs=-12, seconds=1.2)

# ---------------------------------------------------------------- his moves

sound(G + 'step', *[[
    S('suck/in', 0, -3, cut=[.15, .55], ends=.3), S('whoosh_big/reverse', 2, -2, cut=[.5, .88], ends=.32), S('horse/neigh', -14, -6, .15, cut=[.65, .98], fade_in=.15, fade_out=.25, lowpass=3200),
    S('explosion/far', -3, -2, .28, seed=1, cut=[0, .6], fade_out=.3), sub(95, 38, .5, -4, .28), S('whoosh/airy', -7, -5, .28, seed=s)] for s in (1, 2)],
    lufs=-10, seconds=1.2)
sound(G + 'claw', *[[
    S('sword/swing', -4, -1, 0, seed=s), S('sword/swing', -7, -2, .035, seed=s + 1), S('sword/swing', -2, -4, .07, seed=s + 2), S('velcro/rip', -3 - s, -7, .02, cut=[.15, .5], fade_out=.1),
    S('cloth/tear', -1 - s, -5, .05, cut=[.68, .95], fade_out=.1), S('break/rock', -5, 0, .08, seed=s), S('punch/body', -7, -2, .07, seed=s), sub(120, 45, .35, -3, .07)] for s in (1, 2, 3)],
    lufs=-8.5, seconds=1.1)
sound(G + 'pearl', *[[
    S('note/wine_glass', -5, -3, 0, cut=[0, .6], fade_out=.4, bend=[[0, 7], [.35, -7], [.8, -12]]), S('whoosh_fast/whip', -3, 0, 0), S('fire/whoosh', 3, -5, 0, cut=[.08, .8], fade_out=.3),
    S('elephant/trumpet', -4, -11, .02, seed=s, cut=[.1, .4], fade_out=.2), sub(110, 50, .25, -6)] for s in (1, 2)],
    lufs=-11, seconds=1.0)
sound(G + 'tear', [
    S('cloth/tear', -8, 0, 0, cut=[.36, 1.0]), S('velcro/rip', -11, -4, .02, cut=[.05, .58]), S('thunder/crack', 1, 0, 0, seed=1, cut=[.12, 3], fade_out=1.2), S('explosion/near', -5, -3, .08),
    S('elephant/trumpet', -15, -10, .2, seed=2, cut=[.05, .75], fade_in=.2, fade_out=1.2, lowpass=2500), sub(90, 30, 1.1, -3, .08), S('gong/hit', -5, -12, 0, cut=[.1, 2], fade_out=1.5)],
      lufs=-7, seconds=3.0, space='hall')
sound(G + 'dash', [
    S('whoosh_big/jet', -2, 0, 0, cut=[.28, 1.0]), S('pass/flyby', 3, -4, 0, cut=[1.0, 2.8], fade_out=.6), S('lion/roar', -6, -5, .05, seed=1, cut=[.1, .8], fade_out=.4), S('cloth/flag', -6, -7, 0, seed=1, cut=[.15, .8]),
    S('explosion/near', -7, -2, .28), sub(110, 34, .7, -3, .28)],
      lufs=-7.5, seconds=2.0)
sound(G + 'blast', [
    S('explosion/huge', -2, 0, 0), S('explosion/far', -2, -3, 0, cut=[0, 3], fade_out=1.8), S('thunder/crack', -3, -2, 0, seed=2, cut=[.15, 3.2], fade_out=1.5), S('break/rock', -8, -4, .05), S('break/rock', -5, -7, .22, seed=2, events=dict(count=5, gap=.17, softer=-2, loose=.6)),
    S('gong/hit', -9, -10, 0, cut=[.1, 2.3], fade_out=2), sub(75, 28, 1.6, -2)],
      lufs=-6, seconds=3.8, space='hall', over=.45)
sound(G + 'shatter', [
    S('glass/break', -7, 0, 0), S('ice/crack', -5, -2, 0, seed=1, cut=[.45, 1.05]), S('break/rock', -2, -2, .02), S('glass/break', -1, -9, .12, seed=1), S('explosion/near', -3, -3, 0),
    S('gong/hit', 2, -11, 0, cut=[.1, 1.8], fade_out=1.2), sub(130, 40, .5, -5)],
      lufs=-7.5, seconds=2.1, space='hall')
# opens after 1.2 s and pulls until 5.7 s
sound(G + 'hole', [
    S('cymbal/reverse', -5, -5, cut=[.62, 1.5], ends=1.2), S('rise/breath', 0, -3, cut=[.3, 1.5], ends=1.2), S('explosion/huge', -7, -2, 1.2, cut=[0, 1.8], fade_out=1.5), sub(80, 30, 1.6, -3, 1.2),
    S('rocket/launch', -5, -2, 1.2, cut=[.6, 3.95], fade_in=.4, fade_out=.25, spin=dict(rate=[1.4, 3.4], depth=.6, shape='smooth')),
    S('wolf/howl', -14, -7, 1.3, cut=[.45, 2.4], fade_in=.5, fade_out=.3, lowpass=2400), S('elephant/trumpet', -20, -8, 3.2, seed=2, cut=[.1, .88], fade_in=.4, fade_out=.2, lowpass=2000),
    S('swell/gong', -7, -7, 1.3, cut=[1.5, 4.4], fade_in=.5, fade_out=.2), air(4.4, 300, [900, 4200], -13, 1.3, fade_in=.4, fade_out=.2)],
      lufs=-9, seconds=6.6, space='hall')
# one pull of the last hole: a breath drawn in, and the beat it ends on at 1.5 s
sound(G + 'pull', [
    S('thunder/crack', -2, -2, reverse=True, cut=[.2, 1.4], fade_in=.6, ends=1.5), S('cymbal/reverse', -4, -7, cut=[.4, 1.5], ends=1.5), S('bass_drum/orchestral', -3, 0, 1.5, cut=[0, .9], fade_out=.5),
    S('explosion/far', -4, -2, 1.5, seed=1, cut=[0, .8], fade_out=.5), sub(70, 32, .7, -2, 1.5)],
      lufs=-7.5, seconds=2.6, space='hall', over=.45)
sound(G + 'hands', [
    S('knuckles/crack', -4, -2, .05, scatter=dict(rate=9, dur=1.4, pitch=4, gain=9)), S('break/rock', -9, -3, 0, events=dict(count=4, gap=.38, loose=.5)), S('wolf/howl', -10, -4, 0, cut=[.5, 1.4], fade_in=.4, fade_out=.4, lowpass=2800),
    S('scream/person', -17, -7, .1, cut=[.15, .75], fade_in=.5, fade_out=.3, lowpass=2200), S('rumble/quake', -2, -4, 0, dur=1.8, fade_in=.3, fade_out=.4)],
      lufs=-10, seconds=2.3, space='hall')
# a lid that opens on something that already looks: it climbs for 1.7 s and stops when the look comes
sound(G + 'eye', [
    S('bass_drum/orchestral', -5, -2, 0, cut=[0, .9], fade_out=.6), S('heart/beat', -3, -2, .3, cut=[0, .32], events=dict(count=4, gap=.5, faster=.75, softer=1)), S('cymbal/reverse', -3, -4, cut=[.35, 1.5], ends=1.7),
    S('scream/person', -14, -6, reverse=True, cut=[.2, .8], fade_in=.6, lowpass=3000, ends=1.7), S('note/wine_glass', -9, -12, reverse=True, cut=[0, .85], fade_in=.6, ends=1.7)],
      lufs=-9.5, seconds=1.8, fade=0.05)
sound(G + 'gaze', [
    S('thunder/crack', 2, 0, 0, seed=2, cut=[.15, 2.6], fade_out=1.2), S('explosion/near', -2, -2, 0), S('laser/beam', -7, -9, 0, fade_out=.8), S('glass/break', -4, -5, 0), S('scream/person', -7, -9, .03, cut=[.25, 1.0], fade_out=.8),
    sub(120, 32, .9, -3)],
      lufs=-7.5, seconds=2.6, space='hall')
# the aurem falls in on itself until 1.6 s, the pool opens, and he climbs, one pull after another, until 4.4 s
sound(G + 'rise', [
    S('cymbal/reverse', -3, -5, cut=[.3, 1.5], ends=1.6), S('rise/breath', 0, -4, cut=[.1, 1.5], ends=1.6), S('explosion/huge', -6, -1, 1.6, cut=[0, 2], fade_out=1.6), sub(80, 28, 1.7, -3, 1.6),
    S('break/rock', -8, -2, 2.35, events=dict(count=3, gap=.5, softer=1.5)), S('bass_drum/orchestral', -4, -3, 2.35, cut=[0, .7], fade_out=.4, events=dict(count=3, gap=.5, softer=1.5)),
    S('bear/growl', -9, -3, 2.0, cut=[2.3, 3.75], fade_in=.8, fade_out=.1), S('rumble/quake', -3, -8, 1.6, dur=2.0, fade_in=.6), S('thunder/crack', -3, -5, reverse=True, cut=[.2, 1.2], fade_in=.6, ends=4.42)],
      lufs=-8, seconds=5.4, space='hall')

# a wing beat that leaves an edge behind: high and long, where the claw is short and wet
sound(G + 'wave', *[[
    S('whoosh_big/cape', 1 + s, 0, 0, cut=[.1, .9]), S('sword/draw', -7 - s, -7, .06, cut=[.05, .7], fade_out=.4), S('whoosh/spin', -5, -4, .05, seed=s, fade_out=.3), S('cloth/tear', -5, -9, .04, cut=[.4, .8], fade_out=.2),
    sub(150, 50, .4, -6, .04)] for s in (0, 1)],
    lufs=-10.5, seconds=1.0)
# sent back, by the one or by the other
sound(G + 'back', [
    S('anvil/strike', 7, -8, 0, seed=1, cut=[0, 1.0], fade_out=.7), S('note/wine_glass', 2, -2, 0, cut=[0, .8], fade_out=.6), S('glass/break', 3, -9, 0, cut=[0, .5], fade_out=.3), S('whoosh_big/reverse', 4, -6, cut=[.4, .88], ends=.05), S('whoosh_fast/whip', 0, -3, .04), sub(150, 60, .3, -6)],
      lufs=-9.5, seconds=1.1)
# what struck him last goes in and does nothing
sound(G + 'swallow', *[[
    S('suck/in', -5, 0, cut=[.1, .6], ends=.42), S('note/wine_glass', -7 - 2 * s, -6, reverse=True, cut=[0, .5], fade_in=.3, ends=.42), S('water/plop', -12, -3, .40, seed=s), S('bear/growl', -8, -5, .42, cut=[3.4, 4.0], fade_out=.3), sub(90, 40, .3, -4, .42)] for s in (0, 1)],
    lufs=-11, seconds=1.0)
# he is gone, and something runs around out there: it is on the lane after 1.2 s
sound(G + 'stalk', [
    S('pass/flyby', -6, -3, 0, cut=[.2, 1.0], fade_in=.3), S('horse/neigh', -15, -4, .1, cut=[.4, .95], fade_in=.3, lowpass=3000), S('bear/growl', -8, -1, 0, cut=[2.9, 3.7], fade_in=.6), S('heart/beat', -2, -3, 0, cut=[0, .32], events=dict(count=4, gap=.36, faster=.8)),
    S('cymbal/reverse', -4, -5, cut=[.5, 1.5], ends=1.2), S('whoosh_big/reverse', -3, -2, cut=[.2, .88], ends=1.2)],
      lufs=-10, seconds=1.25, fade=.05)
# the ground gives along five lines, and holds until 1.5 s
sound(G + 'crack', [
    S('break/rock', -7, -1, 0, events=dict(count=6, gap=.26, faster=.88, loose=.4)), S('ice/crack', -8, -2, .05, seed=1, cut=[.1, 1.0]), S('velcro/rip', -14, -5, .1, cut=[.05, .58]), S('rumble/quake', -1, -3, 0, dur=1.5, fade_in=.7),
    S('elephant/trumpet', -19, -8, .2, seed=2, cut=[.1, .6], fade_in=.6, lowpass=2200), S('thunder/crack', -1, -3, reverse=True, cut=[.2, 1.2], fade_in=.6, ends=1.5)],
      lufs=-10, seconds=1.55, space='hall', fade=.05)
# a pillar comes down: it is there after 0.8 s
sound(G + 'fall', *[[
    S('pass/jet', 3 - 2 * s, -4, 0, cut=[.2, 1.0], fade_in=.3), S('whoosh_big/reverse', -2 - s, -1, cut=[.3, .88], ends=.8), air(.8, 500, [6500, 1400], -6, 0, fade_in=.3)] for s in (0, 1)],
    lufs=-13, seconds=.85, fade=.05)
sound(G + 'pillar', *[[
    S('explosion/near', -5 - s, 0, 0), S('break/rock', -9, -1, 0, seed=s), S('dumbbell/place', -12, -2, 0, seed=s), S('ice/crack', -9, -7, .03, seed=1, cut=[.3, 1.0]), S('gong/hit', -4 - 2 * s, -11, 0, cut=[.1, 1.5], fade_out=1.2),
    S('break/rock', -6, -8, .2, seed=s + 1, events=dict(count=3, gap=.14, softer=2)), sub(85, 30, .9, -2)] for s in (0, 1)],
    lufs=-8.5, seconds=1.8, space='hall')
# wings shut one over the other, and lock at 0.3 s
sound(G + 'wrap', [
    S('cloth/flag', -9, 0, 0, seed=1, cut=[.1, .8], fade_out=.2), S('wings/flap', -13, -4, .0, cut=[0, .35]), S('leather/grab', -7, -4, .12), S('lock/latch', -10, -3, .28), S('dumbbell/place', -8, -5, .3), S('note/wine_glass', -12, -8, .3, cut=[0, .8], fade_out=.6), sub(95, 45, .4, -5, .3)],
      lufs=-11, seconds=1.4, space='hall')
# bones that close on what stood there
sound(G + 'grab', *[[
    S('knuckles/crack', -6, 0, 0, seed=s, scatter=dict(rate=26, dur=.22, pitch=4, gain=6)), S('twigs/snap', -7, -2, .02, seed=s), S('punch/body', -6, -2, .03, seed=s), S('whoosh_fast/whip', -6, -5, 0), S('wolf/howl', -12, -10, .05, cut=[.6, 1.1], fade_out=.4, lowpass=2600), sub(110, 42, .35, -4, .04)] for s in (1, 2)],
    lufs=-10, seconds=1.0)
# the End of All: it takes the light away until 1.4 s, opens, and hangs there
sound(G + 'last', [
    S('cymbal/reverse', -7, -4, cut=[.55, 1.5], ends=1.4), S('scream/person', -16, -5, reverse=True, cut=[.2, .8], fade_in=.6, lowpass=2600, ends=1.4), S('explosion/huge', -9, 0, 1.4, cut=[0, 2], fade_out=1.8), S('gong/hit', -12, -5, 1.4, cut=[0, 2.6], fade_out=2.4), sub(70, 24, 2.4, -2, 1.4),
    S('wolf/howl', -17, -5, 1.8, cut=[.45, 2.2], fade_in=.8, fade_out=1, lowpass=2200), S('elephant/trumpet', -21, -6, 2.2, seed=2, cut=[.1, .85], fade_in=.6, fade_out=1, lowpass=1900), S('thunder/roll', -5, -6, 1.5, cut=[.1, 3], fade_out=1.5), S('swell/gong', -11, -8, 1.6, cut=[1.5, 4], fade_in=.6, fade_out=1.2)],
      lufs=-7.5, seconds=5.6, space='cathedral', fade=.8)
# everything falls in on one point, faster and faster, and stops at 2 s: what comes then is another sound's
sound(G + 'fallin', [
    S('rise/breath', 0, -3, cut=[.1, 1.5], ends=2.0), S('thunder/crack', -4, 0, reverse=True, cut=[.2, 1.8], fade_in=1, ends=2.0), S('cymbal/reverse', -1, -5, cut=[.1, 1.5], ends=2.0), S('explosion/far', -3, -3, reverse=True, cut=[.05, 1.5], fade_in=1, ends=2.0),
    S('heart/beat', -4, -2, 0, cut=[0, .32], events=dict(count=7, gap=.42, faster=.82)), S('swell/air', -2, -6, 0, fade_in=.8), S('elephant/trumpet', -14, -8, reverse=True, seed=2, cut=[.1, .8], fade_in=.6, lowpass=2600, ends=2.0)],
      lufs=-9, seconds=2.03, fade=.03)

main()
