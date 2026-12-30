#!/usr/bin/env python3
"""The sounds of Orathion, the First Mage. He has no mouth: nothing here is a voice. What is his is gold that groans (a gate, from after it has slammed), breath that only
goes in, a brass so low that it is felt, and one bell, a tubular bell with the fifth over it, whenever he is meant. How, and what it
needs: recorded.py. In events, `softer` is the dB added to each one after the first: below 0 they die away, above 0 they grow. Seconds in the comments are what the scenes are timed to: change them only together with the scenes."""
from recorded import S, air, chord, main, sound, sub

O = 'orathion/'
SCENE = dict(wide=True, space='cathedral')


def bell(gain=0, at=0, pitch=-12, long=3):
    """His bell."""
    return [S('note/tubular_bell', pitch, gain, at, cut=[0, long], fade_out=long * .7), S('note/tubular_bell', pitch + 7, gain - 5, at + .02, cut=[0, long * .8], fade_out=long * .6, pan=.3)]


def drawn(ends, gain=0, *more):
    """A breath that goes in and stops at `ends`."""
    return [S('rise/breath', -3, gain, cut=[0, 1.5], ends=ends), S('cymbal/reverse', -5, gain - 4, cut=[.3, 1.5], ends=ends, pan=-.3), *more]


# ================================================================ the arrival

# the book rises, its runes leave it, and from 2.2 s something reads the pages empty until 3.0 s
sound(O + 'book', [
    S('book/open', -5, -2, .05), S('page/turn', -2, -1, .3, events=dict(count=7, gap=.42, faster=.86, softer=.6), pan=-.35), S('page/turn', 0, -4, .5, seed=1, events=dict(count=6, gap=.4, faster=.86, softer=.6), pan=.4),
    S('shine/sweep', -4, -6, .6), *chord('note/singing_bowl', (-5, 2), -7, .2, .5, cut=[0, 2.6], fade_in=.6, fade_out=.5), S('gasp/breath', -8, -2, reverse=True, cut=[0, .8], ends=3.0), *drawn(3.0, 0), S('bass_drum/orchestral', -6, -3, 3.02, cut=[0, 1], fade_out=.8)],
      lufs=-11, seconds=4.0, **SCENE)
# out of the tear, larger than it: 3 s of cloth, gold and air
sound(O + 'hand_reach', [
    S('whoosh_big/deep', -7, 0, .1, pan=[-.4, .3]), S('pass/flyby', -9, -2, 0, cut=[.3, 1.9], fade_in=.3, fade_out=.7), S('gate/metal', -11, -3, .1, cut=[.56, 1.6], fade_in=.3, fade_out=.5), S('knuckles/crack', -11, -2, .5, cut=[0, .5], events=dict(count=3, gap=.6, loose=.3), pan=.25),
    S('cloth/flag', -10, -5, .4, seed=1, events=dict(count=2, gap=1.1), pan=-.3), S('swell/gong', -9, -4, 0, cut=[1.4, 3.1], fade_in=1, fade_out=.8), S('rumble/quake', -4, -3, 0, dur=2.6, fade_in=.6, fade_out=.7), S('rocket/launch', -6, -9, 0, cut=[.8, 2.9], fade_in=1, fade_out=.8)],
      lufs=-9, seconds=3.6, over=.45, **SCENE)
# five fingers, one after the other within a tenth of a second
sound(O + 'hand_grab', [
    S('whoosh_fast/heavy', -6, -4, 0, cut=[0, .3]), S('break/rock', -9, -1, .1, events=dict(count=4, gap=.04, softer=-1)), S('dumbbell/place', -8, -1, .1), S('explosion/near', -7, 0, .1), S('leather/grab', -8, -2, .14, events=dict(count=3, gap=.16, softer=-2)), S('gong/hit', -10, -7, .1, cut=[0, 1.6], fade_out=1.3),
    S('knuckles/crack', -8, -4, .3, cut=[0, .7], fade_out=.2), sub(95, 30, .9, -2, .1)],
      lufs=-7.5, seconds=2.4, over=.45, wide=True, space='hall')
# the caster burns mana to get out: it catches three times (0, .65 and 1.2 s) and each time there is less of it
sound(O + 'struggle', [
    *[S('magic/cast', 3 - 3 * i, -1 - 2 * i, .65 * i, cut=[.1, .8], fade_out=.25, pan=(-.4, .4, 0)[i]) for i in range(3)], *[S('fire/whoosh', 2 - 3 * i, -3 - 2 * i, .65 * i, cut=[.05, .7], fade_out=.3, pan=(.3, -.3, 0)[i]) for i in range(3)],
    S('leather/grab', -7, -1, .1, events=dict(count=4, gap=.45, loose=.4)), S('power_down/synth', -9, -13, 1.2), S('downlifter/tape', -5, -8, 1.1), S('note/crotales', -12, -13, 0, cut=[0, .6], fade_out=.5, events=dict(count=3, gap=.65, softer=-3))],
      lufs=-10, seconds=2.6, wide=True, space='hall')
# carried through the air in the fist: slow at first, the wind grows until they are through the split at 2.3 s
sound(O + 'drag_sky', [
    S('wind/gale', -2, -1, 0, cut=[2, 4.4], level=[[0, -20], [1.2, -10], [2.25, 5]], fade_in=.2, fade_out=.05), S('pass/jet', -9, -5, cut=[.4, 1.6], ends=2.3, fade_in=1, fade_out=.05, pan=[-.5, .2]), S('rocket/launch', -5, -6, 0, cut=[.5, 2.2], level=[[0, -18], [2.2, 1]], fade_out=.05), S('riser/shepard', -4, -8, cut=[1.9, 3.7], ends=2.3),
    S('cloth/flag', -4, -7, .1, seed=1, events=dict(count=4, gap=.6, faster=.8, softer=2), pan=.35), S('gate/metal', -11, -9, .05, cut=[.56, 1.4], fade_in=.2, fade_out=.4), S('heart/beat', -3, -6, .1, cut=[0, .34], events=dict(count=5, gap=.52, faster=.86, softer=1.2)),
    *drawn(2.3, 0), S('impact/suck', -5, 1, 1.8), S('explosion/near', -7, 4, 2.3), S('explosion/huge', -8, -3, 2.3, cut=[0, 1], fade_out=.8)],
      lufs=-8.5, seconds=3.5, fade=.7, **SCENE)
# the mana message: it gathers in the hand, leaves at .5 s, and is heard going to four sides
sound(O + 'call', [
    S('heal/glow', 0, -2, cut=[0, .9], ends=.5), S('magic/cast', 4, 0, .3, cut=[.2, 1.1]), S('whoosh/airy', 0, -2, .5), *[S('note/hand_bell', p, -4 - i, .5 + .16 * i, cut=[0, 2], fade_out=1.7, pan=q) for i, (p, q) in enumerate(((0, -.2), (4, .5), (7, -.6), (12, .7)))],
    S('shine/sweep', 0, -7, .55), S('note/wine_glass', 0, -9, .5, cut=[0, 2.4], fade_out=2), S('pass/air', 5, -8, .55, pan=[0, .8]), S('pass/air', 6, -8, .7, pan=[0, -.8])],
      lufs=-11, seconds=3.4, **SCENE)
# drawn shut for 1.5 s; what follows is another place: no wind, a bell very far away
sound(O + 'rift_close', [
    S('cloth/tear', -10, -3, reverse=True, cut=[.36, 1.0], ends=1.5, pan=[.6, -.2]), S('thunder/crack', -3, -2, reverse=True, cut=[.2, 1.5], fade_in=.8, ends=1.5), *drawn(1.5, 0), S('impact/suck', -5, 0, 1.0), S('boom/door', -9, 0, 1.5), S('explosion/near', -8, -1, 1.5), sub(80, 26, 1.4, -2, 1.5),
    S('note/tubular_bell', -12, -13, 2.6, cut=[0, 2.4], fade_out=2, lowpass=1800), S('swell/air', -8, -13, 2.0, fade_in=.8, fade_out=1)],
      lufs=-8.5, seconds=5.2, over=.45, **SCENE)
# the sky itself: a dry snap at 0 s, the crack runs from one horizon to the other until .7 s, and at .9 s the two halves let go of each other
sound(O + 'sky_split', [
    S('ice/crack', -2, 3, 0, seed=2, cut=[0, .4], fade_out=.2), S('whip/crack', -7, 0, 0, cut=[.19, .5]), S('break/glass', -10, -2, 0, cut=[0, .5], fade_out=.3),
    S('ice/crack', -9, 0, .06, seed=1, cut=[0, .6], events=dict(count=4, gap=.17, loose=.2, softer=.8), pan=[-.9, .9]), S('glass/break', -12, -4, .12, cut=[0, .5], events=dict(count=4, gap=.15, loose=.3, softer=.6), pan=[-.8, .9]), S('cymbal/reverse', -4, -6, cut=[.6, 1.5], ends=.88),
    S('explosion/huge', -7, 3, .9, cut=[0, 3], fade_out=2), S('thunder/crack', -7, 0, .9, seed=1, cut=[.12, 3], fade_out=1.8), S('break/rock', -13, -3, .95, events=dict(count=5, gap=.3, loose=.5, softer=-3), pan=.6), S('gate/metal', -14, -7, 1.0, cut=[.56, 1.8], fade_in=.2, fade_out=1),
    S('rumble/quake', -8, 1, .9, dur=2.5, fade_out=1.5), sub(72, 24, 2.4, 0, .9)],
      lufs=-6.5, seconds=4.2, over=.45, fade=1.2, **SCENE)
# the halves are dragged back for .8 s and meet at .8 s; nothing rings for long, there is only a sky again
sound(O + 'sky_close', [
    S('rumble/quake', -5, -2, 0, dur=.8, level=[[0, -12], [.78, 2]], fade_out=.03), S('slide/sweep', -13, -7, 0, cut=[0, .7], fade_out=.05), S('thunder/crack', -5, -2, reverse=True, cut=[.2, 1.0], fade_in=.4, ends=.8), S('break/rock', -11, -8, .05, events=dict(count=4, gap=.18, faster=.9, softer=1.5), pan=.5), *drawn(.8, -2),
    S('explosion/huge', -8, 3, .8, cut=[0, 1.5], fade_out=1), S('boom/door', -10, 2, .8), S('explosion/near', -8, 0, .8), S('ice/crack', -8, -4, .81, cut=[0, .7], fade_out=.4, pan=-.3), sub(85, 26, 1.1, 0, .8)],
      lufs=-7.5, seconds=2.5, over=.35, fade=.8, **SCENE)
# wings of light in a fist: crystal at once, and the spell that held them goes out
sound(O + 'wings_break', [
    S('glass/break', -1, 1, 0, pan=-.4), S('break/glass', -4, 1, 0, cut=[0, .55], fade_out=.4, pan=.4), S('ice/crack', 0, -1, 0, seed=1, cut=[0, .6], fade_out=.3), S('leather/grab', -8, -3, 0), S('bass_drum/orchestral', -2, -1, 0, cut=[0, .7], fade_out=.5),
    S('glass/tap', 4, -9, .08, cut=[0, .5], fade_out=.3, events=dict(count=6, gap=.09, faster=1.08, loose=.4, softer=-1.4), pan=.6), S('note/crotales', -8, -9, .02, cut=[0, 1], fade_out=.8, bend=[[0, 0], [1, -5]]), S('magic/cast', 2, -4, reverse=False, at=.05, cut=[.1, .9], fade_out=.6, bend=[[0, 0], [.8, -9]]), S('downlifter/tape', 0, -9, .05, cut=[0, 1], fade_out=.5)],
      lufs=-10, seconds=1.5, over=.35, fade=.5, wide=True, space='hall')
# the player falls through the void: 3.5 s of air that grows, and then none at all, cut when the spell begins
sound(O + 'void_fall', [
    S('wind/gale', -3, -1, 0, cut=[1, 5], level=[[0, -16], [1.5, -8], [3.45, 4]], fade_in=.15, fade_out=.03), S('wind/window', -1, -5, 0, cut=[1, 4.6], level=[[0, -12], [3.4, 2]], fade_in=.3, fade_out=.03, pan=[-.5, .5]), S('wind/open', 3, -3, 0, cut=[0, 4.6], level=[[0, -14], [3.4, 2]], fade_out=.03, pan=[.6, -.6]),
    S('cloth/flag', -1, -7, .1, seed=1, events=dict(count=7, gap=.62, faster=.9, softer=1.4), cut=[0, .7], fade_out=.1, pan=.4), S('riser/shepard', -7, -14, cut=[.6, 3.6], ends=3.5, fade_in=.8), S('rumble/quake', -10, -8, 0, dur=3.45, level=[[0, -12], [3.4, 0]], fade_out=.03), S('heart/beat', -4, -9, .3, cut=[0, .34], events=dict(count=6, gap=.66, faster=.92, softer=1))],
      lufs=-10, seconds=3.5, fade=.03, **SCENE)
# the player's own magic, so it is bright: forty blocks fly in and lock one by one, sparse at 0 s and tight at 1.2 s, and two feet land on them at 1.3 s
sound(O + 'arena_first', [
    S('magic/cast', 5, -4, 0, cut=[.1, 1.1], fade_out=.4), S('dumbbell/place', 3, -4, 0, cut=[0, .3], fade_out=.1, events=dict(count=14, gap=.19, faster=.86, loose=.1, softer=.2), pan=-.5), S('step/stone', -3, -3, .06, cut=[0, .3], fade_out=.1, events=dict(count=15, gap=.17, faster=.87, loose=.1, softer=.2), pan=.5), S('glass/clink', -5, -9, .1, cut=[0, .3], fade_out=.15, events=dict(count=11, gap=.2, faster=.85, loose=.1)),
    S('whoosh_fast/crisp', -2, -9, 0, cut=[0, .3], events=dict(count=8, gap=.22, faster=.86, loose=.2), pan=.7), *chord('note/hand_bell', (0, 7, 12), -10, .28, .05, cut=[0, 1.4], fade_out=1.1), S('shine/sweep', 2, -10, .2),
    S('land/concrete', -4, 4, 1.3), S('explosion/small', -6, -3, 1.3), sub(110, 45, .5, -5, 1.3)],
      lufs=-9, seconds=2.4, over=.35, fade=.6, **SCENE)
# both hands down at 0 s, and the rest of the disc rises in a wave that runs away from the player until all of it locks at 2.9 s
sound(O + 'arena_raise', [
    S('explosion/near', -5, 0, 0), S('magic/cast', 0, -1, 0, cut=[.1, 1.3], fade_out=.6), sub(120, 45, .7, -3, 0), S('rumble/quake', -5, -3, .05, dur=2.6, level=[[0, 0], [2.5, -9]], fade_in=.3, fade_out=.3),
    S('heavy_drop/floor', -3, -4, .25, cut=[0, .6], fade_out=.3, events=dict(count=8, gap=.36, faster=.96, loose=.1, softer=-1), pan=.6), S('dumbbell/place', -3, -2, .15, cut=[0, .4], fade_out=.2, events=dict(count=17, gap=.2, faster=.965, loose=.2, softer=-.5), pan=-.6), S('slide/panel', -7, -5, .1, events=dict(count=7, gap=.36, faster=.96, loose=.2, softer=-.9), pan=.4),
    *chord('note/hand_bell', (-5, 2), -10, .4, .5, cut=[0, 2], fade_out=1.6), S('boom/door', -10, 6, 2.86), S('explosion/near', -8, 5, 2.9), S('explosion/huge', -9, 5, 2.9, cut=[0, 1.4], fade_out=1.1)],
      lufs=-8.5, seconds=4.8, over=.4, fade=1, **SCENE)
# he is there: from .8 s, all of him
sound(O + 'presence', [
    *drawn(.8, -2), S('braam/brass', -10, 0, .8, cut=[.45, 3], fade_out=2, bend=[[0, 0], [4, -1]]), S('gong/hit', -11, 0, .8, cut=[0, 6], fade_out=4), S('swell/gong', -12, -4, 1.0, cut=[.8, 3.6], fade_in=1, fade_out=2.4), *bell(-1, .8, long=5),
    S('gate/metal', -14, -5, 1.6, cut=[.56, 1.9], fade_in=.5, fade_out=1.4, pan=-.4), S('explosion/huge', -8, -1, .8, cut=[0, 2.6], fade_out=2.4), S('glass/clink', -2, -17, 1.8, scatter=dict(rate=6, rate_to=2, dur=3.6, pitch=9, gain=9, pan=.9)), sub(58, 26, 3.4, -2, .8)],
      lufs=-7.5, seconds=7.4, over=.5, fade=1.5, **SCENE)
# gold letters burn into the sky
sound(O + 'phrase', *[[
    S('match/strike', -10, -3, 0, fade_out=.4, pan=[-.5, .5]), S('sword/draw', -9, -4, .05, cut=[.05, 1.1], fade_out=.5, pan=[-.4, .5]), *bell(-1, .1, pitch=-12 + p, long=2.6), S('gong/hit', -8, -6, .1, cut=[0, 2.4], fade_out=2), S('pencil/write', -9, -9, .1, cut=[.1, .9], fade_out=.4), S('bass_drum/orchestral', -5, -3, .1, cut=[0, 1.2], fade_out=.9)] for p in (0, -2)],
    lufs=-11, seconds=3.4, **SCENE)
# the one line that is not his: no gold, no bell, a warm hand on a harp and a real breath out
sound(O + 'phrase_last', [
    *[S('note/harp', p, -3, .1 + .22 * i, cut=[0, 3.4], fade_out=2.6, pan=(-.4, .1, .4, -.1, .2)[i]) for i, p in enumerate((-12, -5, 0, 4, 11))], S('pad/strings', -5, -9, .2, fade_in=1, fade_out=1.4), S('sigh/person', -4, -9, .4, fade_out=.8, lowpass=4500), S('note/felt_piano', -12, -5, .1, cut=[0, 3.4], fade_out=2.4), S('forest/morning', 0, -20, .9, cut=[2, 6], fade_in=1.5, fade_out=1.6)],
      lufs=-13, seconds=5.4, over=.1, fade=1, **SCENE)

# ================================================================ the call to the others: short, because they are busy with something else

sound(O + 'invite', [
    *[S('note/hand_bell', p, -2 - i, .16 * i, cut=[0, 1.6], fade_out=1.4, pan=q) for i, (p, q) in enumerate(((0, -.3), (4, .3), (7, 0)))], S('heal/glow', 2, -7, 0), S('heart/beat', -2, -4, .1, cut=[0, .75]), S('note/tubular_bell', -12, -9, .5, cut=[0, 1.6], fade_out=1.4)],
      lufs=-13, seconds=2.4, over=.2, wide=True, space='hall')
sound(O + 'accept', [
    *chord('note/hand_bell', (7, 12), -3, 0, .1, cut=[0, 1], fade_out=.9), S('magic/cast', 2, -1, 0, cut=[.2, 1.1]), S('whoosh/airy', 0, -3, .05), S('rise/breath', 3, -5, 0, cut=[.5, 1.5])],
      lufs=-13, seconds=1.5, over=.2, wide=True, space='hall')
sound(O + 'refuse', [
    *chord('note/hand_bell', (4, 0), -4, 0, .13, cut=[0, .8], fade_out=.7), S('blow/puff', -2, -2, .05), S('downlifter/tape', 0, -12, 0)],
      lufs=-15, seconds=1.1, over=.1, wide=True)

# ================================================================ the planet

# four arms go up and everything he ever took goes into them, until 4.0 s
sound(O + 'gather', [
    S('rise/breath', -8, 0, cut=[0, 1.5], ends=4.0), S('swell/gong', -5, -4, cut=[0, 3], fade_in=2.6, ends=4.0), S('roll/timpani', -5, -3, cut=[1.6, 4.5], ends=4.0), S('sparkle/magic', -5, -8, .3, cut=[0, 2.7], level=[[0, -14], [3.6, 0]], fade_out=.05, spin=dict(rate=[1, 6], depth=.5, shape='smooth')),
    S('gate/metal', -12, -10, .1, cut=[.56, 2], fade_in=.4, fade_out=.8, pan=-.3), S('cloth/flag', -9, -13, .4, events=dict(count=3, gap=1, softer=2), pan=.4), S('pad/strings', -12, -5, 0, fade_in=2.4, fade_out=.1), S('thunder/crack', -4, -2, reverse=True, cut=[.2, 2], fade_in=1.5, ends=4.0), S('cymbal/reverse', -6, -3, cut=[.1, 1.5], ends=4.0), S('scream/person', -20, -11, reverse=True, cut=[.2, .9], fade_in=1, lowpass=1500, ends=4.0)],
      lufs=-8.5, seconds=4.05, fade=.05, **SCENE)
# the beams take hold, the world comes off its place at 1.0 s with everything that was on it
sound(O + 'pull', [
    S('laser/beam', -12, -4, 0, dur=2.6, fade_in=.1, fade_out=1), S('chain/rattle', -11, -5, .1, events=dict(count=2, gap=.45), pan=-.3), S('tree/fall', -12, 0, .7, cut=[.6, 3], fade_out=1.5), S('break/rock', -10, 0, 1.0, events=dict(count=6, gap=.5, loose=.5, softer=-1), pan=.3), S('explosion/huge', -7, 0, 1.0),
    S('ship_horn/blast', -12, -7, 1.0, cut=[.2, 2.2], fade_in=.3, fade_out=1.6, bend=[[0, -3], [3, -9]]), S('rumble/quake', -6, -1, .8, dur=3.6, fade_in=.3, fade_out=1.4), S('gate/metal', -16, -4, 1.2, cut=[.56, 1.8], fade_out=1), sub(62, 27, 3, -1, 1.0), S('wind/gale', -6, -8, 1.2, cut=[1, 3.6], fade_in=.6, fade_out=1.6)],
      lufs=-7, seconds=5.6, over=.5, fade=1, **SCENE)
# two hands up, and from .6 s one plate of light after another until it covers the arena
sound(O + 'shield_open', [
    S('rise/breath', 2, -2, cut=[.4, 1.5], ends=.6), S('note/singing_bowl', -5, -1, .6, cut=[0, 3], fade_out=1.6), S('note/wine_glass', 0, -5, .6, cut=[0, 2.8], fade_out=1.6), S('explosion/near', -4, -2, .6), S('sword/draw', -6, -3, .6, cut=[.05, 1.2], fade_out=.5), S('glass/tap', -3, -1, .65, events=dict(count=14, gap=.17, faster=.92, loose=.2), pan=-.5), S('glass/knock', -5, -4, .7, cut=[0, .4], events=dict(count=12, gap=.18, faster=.92, loose=.2), pan=.5),
    *chord('note/hand_bell', (-12, -5, 0, 4), -7, .7, .22, cut=[0, 2.2], fade_out=1.8), sub(90, 45, 1.6, -4, .6)],
      lufs=-8, seconds=4.0, **SCENE)
# a world against a wall of light, at once
sound(O + 'planet_hit', [
    S('explosion/huge', -9, 1, 0), S('explosion/huge', -3, -2, .03, cut=[0, 2.6], fade_out=1.6, pan=.3), S('gong/hit', -14, 0, 0, cut=[0, 4], fade_out=2.6), S('note/church_bell', -14, -3, 0, cut=[0, 3], fade_out=2.6), S('thunder/crack', -6, -1, 0, seed=2, cut=[.12, 3.6], fade_out=2, pan=-.3), S('glass/break', -9, -3, .02), S('impact/metal', -5, -3, 0),
    S('break/rock', -12, 0, .15, events=dict(count=7, gap=.33, loose=.6, softer=-1.4), pan=.4), S('hail/car', -9, -8, .5, cut=[0, 2], fade_in=.3, fade_out=1.6), sub(66, 24, 3.4, 0), sub(130, 40, .6, -3)],
      lufs=-5.5, seconds=6.0, over=.55, fade=1.4, **SCENE)
sound(O + 'shield_crack', *[[
    S('ice/crack', -6 - s, 0, 0, seed=s, cut=[0, .95], fade_out=.3, pan=(-.4, .4, 0)[s]), S('glass/break', -7, -4, .02, seed=s, pan=(.3, -.3, .2)[s]), S('note/singing_bowl', -5 - s, -6, 0, cut=[0, 1.6], fade_out=1.3, bend=[[0, 0], [1.2, -2]]), S('hit/metal', -9, -4, 0), S('explosion/near', -6, -5, 0), sub(120, 48, .5, -6)] for s in (0, 1, 2)],
    lufs=-9, seconds=1.8, wide=True, space='hall')
# ---------------------------------------------------------------- the shield while it is held: heard again and again for seventeen seconds, so short and never the same weight
# the planet leans on it once more
sound(O + 'ward_pulse', [
    S('boom/heavy', -7, 2, 0), S('explosion/near', -11, 0, 0), S('gong/hit', -14, -5, 0, cut=[0, .9], fade_out=.7), S('note/singing_bowl', -10, -5, .01, cut=[0, .9], fade_out=.7), S('glass/knock', -8, -5, .02, cut=[0, .4], fade_out=.2, events=dict(count=3, gap=.07, softer=-3)), S('break/rock', -13, -5, .05, events=dict(count=3, gap=.12, softer=-3)), sub(78, 34, .7, 0)],
      lufs=-15, seconds=1.0, over=.5, fade=.4, wide=True, space='hall')
# a plate of it goes for good: one crack that runs, and the piece rings as it falls away
sound(O + 'ward_fracture', [
    S('ice/crack', -3, 2, 0, seed=2, cut=[0, .5], fade_out=.2, pan=[-.4, .5]), S('glass/break', -5, -1, .05, cut=[0, .8], fade_out=.4), S('note/singing_bowl', -2, -7, .04, cut=[0, 1.1], fade_out=.9, bend=[[0, 0], [1, -3]]), S('glass/clink', -4, -9, .25, cut=[0, .4], events=dict(count=4, gap=.13, faster=1.2, softer=-3), pan=.4), S('hit/metal', -9, -5, .03)],
      lufs=-16, seconds=1.4, over=.25, fade=.5, wide=True, space='hall')
# somebody puts strength into it and it answers
sound(O + 'ward_surge', [
    S('whoosh/airy', -3, 0, 0), S('magic/cast', -2, 1, .05, cut=[.1, 1.0], fade_out=.5), S('note/singing_bowl', 2, -4, .1, cut=[0, 1.2], fade_out=.9), S('note/singing_bowl', -3, -5, .12, cut=[0, 1.2], fade_out=.9), S('explosion/near', -7, -3, .08), S('shine/sweep', -5, -8, .1), sub(60, 100, .5, -3, .05)],
      lufs=-15, seconds=1.4, over=.3, fade=.5, wide=True, space='hall')
# a friend's mana arrives at .7 s: warm, the only thing here that rises and is not swallowed
sound(O + 'gift', *[[
    S('pass/air', -2, -2, 0, cut=[0, 1.2], pan=[(-.9, .9)[s], 0]), S('heal/glow', -3, 0, .1), *chord('note/harp', (0, 4, 7, 12) if s else (0, 5, 9, 12), -3, .3, .1, cut=[0, 1.6], fade_out=1.3), S('magic/cast', 0, -2, .5, cut=[.1, 1.1]), S('pad/strings', -5, -9, .3, fade_in=.5, fade_out=1), S('heart/beat', -3, 0, .7, cut=[0, .75]), S('bass_drum/orchestral', -2, -1, .7, cut=[0, 1], fade_out=.8)] for s in (0, 1)],
    lufs=-11, seconds=2.6, **SCENE)
# a golden page enters the shield; the scene plays it five times, each higher
sound(O + 'page', [
    S('page/turn', -1, -1, 0, cut=[0, .8]), S('sword/draw', 0, -7, 0, cut=[.05, .8], fade_out=.4), *chord('note/hand_bell', (-5, 0, 7), -4, .12, .03, cut=[0, 2], fade_out=1.7), S('note/dulcimer', -12, -4, .12, cut=[0, 1.8], fade_out=1.4), S('explosion/small', -7, -5, .12), S('shine/sweep', 0, -3, .1), S('note/crotales', -12, -10, .14, cut=[0, 1.8], fade_out=1.6)],
      lufs=-10, seconds=2.4, **SCENE)
# the weight turns round at 1.0 s and a world goes back where it came from
sound(O + 'push', [
    *drawn(1.0, 0), S('thunder/crack', -4, -3, reverse=True, cut=[.2, 1.0], fade_in=.6, ends=1.0), S('explosion/huge', -4, 0, 1.0), S('note/singing_bowl', -12, -3, 1.0, cut=[0, 3], fade_out=2), *chord('note/church_bell', (-12, -5), -3, 1.0, 0, cut=[0, 3], fade_out=2.4), S('rocket/launch', -7, 0, 1.0, cut=[.6, 3.4], level=[[0, 0], [3.4, -12]], fade_out=1), S('pass/jet', -10, -3, 1.1, cut=[1.4, 3.4], fade_in=.2, fade_out=1.6),
    S('crowd/cheer', -14, -13, 1.2, cut=[.3, 2], fade_in=.8, fade_out=1.4, lowpass=1600), sub(48, 85, 1.6, -3, 1.0)],
      lufs=-6.5, seconds=5.4, over=.45, fade=1.4, **SCENE)
# it goes through him at .1 s, and .9 s later there is no sound left in the world
sound(O + 'pierce', [
    S('explosion/huge', -4, 0, .1), S('thunder/crack', 0, 0, .1, seed=1, cut=[.12, 2]), S('gong/hit', -5, -2, .1, cut=[0, 2]), S('glass/break', -9, 0, .1), S('break/glass', -8, -2, .14), S('braam/brass', -6, -3, .1, cut=[.55, 1.8]), S('whoosh_big/thump_deep', -4, -2, 0), sub(110, 26, 1, 0, .1), S('rise/breath', 2, 0, cut=[.6, 1.5], ends=1.0), S('note/crotales', -12, -10, .1, cut=[0, 2])],
      lufs=-5.5, seconds=1.0, over=.5, fade=.12, **SCENE)

# ================================================================ his death

# he cracks at once and comes apart from 1 to 8 s; what he ate leaves him, and it rises
sound(O + 'unravel', [
    S('ice/crack', -12, 0, 0, seed=1, cut=[0, 1.0], events=dict(count=3, gap=1.3, softer=-2), pan=-.3), S('gate/metal', -17, -1, .1, cut=[.56, 2.2], fade_out=1), S('gong/hit', -14, -2, 0, cut=[0, 6.5], fade_out=4), S('glass/clink', -4, -7, 1, scatter=dict(rate=4, rate_to=26, dur=6.4, pitch=10, gain=10, pan=1)),
    S('sigh/person', -11, -3, 1.4, events=dict(count=5, gap=1.2, loose=.5, softer=-1), pan=.5), S('sigh/person', -6, -6, 2.0, seed=1, events=dict(count=5, gap=1.1, loose=.5, softer=-1), pan=-.5), S('pad/strings', -12, -5, 2, fade_in=1.6, fade_out=1.8), S('pad/strings', -5, -6, 3.6, fade_in=1.4, fade_out=1.6), S('pad/strings', 0, -6, 5.2, fade_in=1.2, fade_out=1.6),
    S('sparkle/magic', -2, -9, 1.5, cut=[0, 6.5], fade_in=3, fade_out=2), S('wind/open', 2, -9, 1, cut=[0, 7], fade_in=3, fade_out=2), *drawn(8.0, -7)[:1]],
      lufs=-9, seconds=9.4, over=.25, fade=1.6, **SCENE)
# a dead world lights again; played once for each, each time higher
sound(O + 'world_lit', [
    S('match/strike', -7, -5, 0, fade_out=.4), S('fire/whoosh', -4, -3, 0, cut=[.05, 1.2], fade_out=.6), S('note/singing_bowl', 0, -1, .1, cut=[0, 2.6], fade_out=2), S('shine/sweep', -2, -6, .1), *chord('note/hand_bell', (0, 7), -3, .1, .04, cut=[0, 2.2], fade_out=1.9), S('bass_drum/orchestral', -2, -4, .1, cut=[0, 1.2], fade_out=.9), S('note/harp', 0, -5, .12, cut=[0, 2], fade_out=1.6)],
      lufs=-10.5, seconds=3.2, over=.25, **SCENE)
# the Compendium comes back: it falls, is caught at .3 s, and something in it is still breathing at 1.6 s
sound(O + 'book_back', [
    S('page/turn', 1, -5, 0, cut=[0, .4], fade_out=.1), S('book/shut', -4, 0, .3), S('thump/book', -4, 0, .3), S('hands/rub', -4, -11, .34, cut=[0, .4], fade_out=.2), S('gasp/breath', -14, -25, 1.6, reverse=True, lowpass=1800), S('note/tubular_bell', -12, -24, 1.9, cut=[0, 1.8], fade_out=1.6)],
      lufs=-18, seconds=3.8, over=.3, fade=.8, wide=True, space='hall')

# ================================================================ his body, heard from where it is

sound(O + 'idle',
      [S('gate/metal', -17, 0, 0, cut=[.56, 1.6], fade_in=.6, fade_out=1.2), S('swell/gong', -12, -4, .2, cut=[1, 2.4], fade_in=.8, fade_out=1.2), S('gasp/breath', -15, -3, .6, reverse=True, fade_in=.5, lowpass=1800), S('glass/clink', -5, -13, .3, scatter=dict(rate=4, dur=2.4, pitch=8, gain=8))],
      [S('door/creak', -17, 0, .1, cut=[.3, 1.4], fade_in=.5, fade_out=1), S('cloth/flag', -13, -3, 0), S('rumble/quake', -7, -5, 0, dur=2.6, fade_in=.8, fade_out=1), S('note/singing_bowl', -12, -6, .3, cut=[0, 1.8], fade_in=.5, fade_out=1.4)],
      [S('gasp/breath', -17, 0, .2, reverse=True, lowpass=2200), S('rise/breath', -10, -4, 0, cut=[.3, 1.2], fade_out=.4), S('swing/creak', -16, -4, .4, cut=[.3, 1.4], fade_in=.4, fade_out=.8), S('note/tubular_bell', -14, -10, .8, cut=[0, 1.6], fade_out=1.4)],
      [S('gate/metal', -20, 0, .2, cut=[1.0, 2.2], fade_in=.6, fade_out=1), S('heart/beat', -12, 1, .4, cut=[0, .75], events=dict(count=2, gap=1.5)), S('leather/grab', -13, -5, .9), S('swell/air', -14, -5, 0, fade_in=.8, fade_out=1.4)],
      [S('chain/rattle', -13, -4, .2, cut=[0, 1.2], fade_in=.2, fade_out=.6), S('cloth/flag', -14, -1, .1, seed=1, events=dict(count=2, gap=1.1)), S('sigh/person', -15, -2, .8, lowpass=1600, fade_out=.8), S('gong/hit', -17, -8, .3, cut=[.1, 2.4], fade_in=.4, fade_out=1.8)],
      lufs=-12, seconds=4.0, space='cathedral', fade=1)
sound(O + 'hurt', *[[
    S('gong/hit', -8 - s, -9, 0, cut=[.1, 1.4], fade_out=1.2), S('anvil/strike', -9 + s, 0, 0, seed=s % 2, cut=[0, 1], fade_out=.7), S('glass/break', -6 - s, -4, 0, seed=s, cut=[.06, .8]), S('punch/body', -9, 1, 0, seed=s, cut=[(.06, .06, 0)[s], .7]), S('gasp/breath', -12, -6, .05, cut=[.15, .7], fade_out=.2, lowpass=2200)] for s in (0, 1, 2)],
    lufs=-10, seconds=1.6, space='hall')
# a crack runs through the helm and a piece of gold falls for a long time
sound(O + 'helm', [
    S('ice/crack', -10, 0, 0, seed=1, cut=[0, 1], fade_out=.2), S('gate/metal', -10, -1, 0, cut=[1.2, 2.3], fade_out=.6), S('anvil/strike', -9, 0, 0), S('gong/hit', -6, -3, 0, cut=[0, 3], fade_out=2.4), S('explosion/near', -5, -2, 0), S('metal/drop', -12, -3, 1.3), S('metal/drop', -9, -8, 2.0, seed=1), S('thunder/crack', -3, -5, 0, seed=1, cut=[.12, 1.8], fade_out=1.2), sub(100, 34, .9, -4)],
      lufs=-7.5, seconds=4.0, space='cathedral')
sound(O + 'arm', *[[
    S('whoosh_big/' + w, -9, 0, 0), S('cloth/flag', -12, -3, .1, seed=s), S('gate/metal', -14 - s, -11, .1, cut=[.56, 1.3], fade_in=.6, fade_out=.6), S('pass/flyby', -10, -5, 0, cut=[.6, 1.8], fade_in=.3, fade_out=.6)] for s, w in enumerate(('cape', 'deep', 'gust'))],
    lufs=-11, seconds=2.4, space='hall')
sound(O + 'cast', *[[
    S('rise/breath', -4, -2, cut=[.6, 1.5], ends=.7), S('explosion/near', -7, 0, .7), S('magic/cast', -9, 0, .1), S('braam/hit', -8, -5, .7, fade_out=.8), S('note/tubular_bell', -12 + 2 * s, -3, .7, cut=[0, 2], fade_out=1.7), S('thunder/crack', -2, -4, .7, seed=1 + s, cut=[.15, 1.6], fade_out=1), sub(90, 34, .8, -3, .7)] for s in (0, 1)],
    lufs=-8.5, seconds=3.0, space='cathedral')
# one finger, and what it means
sound(O + 'point', [
    S('knuckles/crack', -14, 0, 0, cut=[0, .5], fade_out=.1), S('whoosh/low', -6, -1, 0, cut=[.1, .9], fade_out=.3), S('note/tubular_bell', -12, 0, .4, cut=[0, 2.4], fade_out=2), S('bass_drum/orchestral', -7, 0, .4, cut=[0, 1.4], fade_out=1), S('gasp/breath', -12, -6, reverse=True, cut=[0, .6], ends=.4, fade_in=.2)],
      lufs=-10, seconds=2.8, space='cathedral')
# closed at .3 s, with a page of gold inside
sound(O + 'fist', [
    S('knuckles/crack', -12, 0, 0, cut=[0, .8], fade_out=.3), S('leather/grab', -11, -1, .1, events=dict(count=2, gap=.15)), S('gate/metal', -9, -3, .3, cut=[1.3, 2.3], fade_out=.6), S('dumbbell/place', -10, 0, .3), S('explosion/near', -8, -2, .3), S('gong/hit', -11, -5, .3, cut=[0, 2], fade_out=1.6), sub(80, 30, .9, -3, .3)],
      lufs=-8.5, seconds=2.6, space='cathedral')
# a world goes by, closest at 2.0 s
sound(O + 'planet', *[[
    S('pass/jet', -14 - 2 * s, 0, 0, cut=[1.0, 2.6], fade_in=.8, fade_out=1.4), S('rumble/quake', -9, -2, 0, dur=4, fade_in=1.8, fade_out=1.8), S('train/pass', -20, -7, .4, cut=[.5, 1.5], fade_in=1, fade_out=1.4, lowpass=900), S('whoosh/low', -9, -3, .8), (S('wind/mountain', -8, -6, 0, cut=[1, 3.4], fade_in=1.6, fade_out=1.8) if s else S('fire/large', -10, -6, 0, cut=[1, 3.2], fade_in=1.6, fade_out=1.8))] for s in (0, 1)],
    lufs=-12, seconds=4.6, space='hall', over=.5, fade=1.2)

# ================================================================ his place

# somebody falls through the clouds, .6 s, and stands on the arena again
sound(O + 'fall', [
    S('fall/air', 0, 0, 0, cut=[0, .7], fade_out=.1), S('suck/in', -3, -2, cut=[0, .6], ends=.6), S('teleport/in', -5, -3, .55), S('land/concrete', -4, 0, .62), S('explosion/near', -5, -4, .6), S('note/tubular_bell', -12, -9, .62, cut=[0, 1.2], fade_out=1)],
      lufs=-10.5, seconds=2.0, space='hall')
# the broken arena goes back together, the last stone at 3.0 s
sound(O + 'arena', [
    S('break/rock', -5, -1, 0, reverse=True, events=dict(count=7, gap=.4, faster=.9, softer=.8)), S('rumble/quake', -3, -2, 0, dur=3, fade_in=.8, fade_out=.1), S('slide/panel', -9, 0, .3, events=dict(count=8, gap=.36, faster=.95, loose=.3)), S('swell/gong', -5, -6, cut=[1, 3.2], fade_in=1, ends=3.0), S('heavy_drop/floor', -8, 0, 3.0), S('explosion/near', -8, -2, 3.0), S('note/tubular_bell', -12, -5, 3.0, cut=[0, 1.8], fade_out=1.6), sub(80, 32, .8, -4, 3.0)],
      lufs=-9, seconds=4.8, space='hall')
# now and then, from far away
sound(O + 'far',
      [S('note/tubular_bell', -14, 0, 0, cut=[0, 4], fade_out=3, lowpass=1600), S('note/church_bell', -14, -7, .05, cut=[0, 3.4], fade_out=2.8, lowpass=1200)],
      [S('page/turn', -15, 0, .1, lowpass=2600), S('cloth/flag', -15, -6, .5, lowpass=1800)],
      [S('break/rock', -10, 0, .1, events=dict(count=4, gap=.45, loose=.7, softer=-3), lowpass=1800), S('explosion/far', -9, -6, 0, lowpass=700)],
      [S('gate/metal', -20, 0, 0, cut=[.56, 1.6], fade_in=.8, fade_out=1.6, lowpass=1600), S('wolf/howl', -19, -9, .4, cut=[.5, 1.7], fade_in=1, fade_out=1.4, lowpass=900)],
      lufs=-17, seconds=5.0, space='cathedral', fade=1.5)

# ================================================================ what goes on for as long as it takes: OrathionSounds.loop

# the emptiness between the islands
sound(O + 'void', [
    S('wind/open', -9, 0, 0, cut=[0, 12]), S('wind/mountain', -12, -5, 0, cut=[0, 9], pan=-.5), S('space_hum/ship', -5, -7, 0, cut=[0, 12]), S('note/singing_bowl', -17, -10, 1, cut=[0, 5.5], fade_in=3, fade_out=4, pan=.4), S('note/singing_bowl', -10, -13, 7, cut=[0, 5.5], fade_in=3, fade_out=4, pan=-.4), S('glass/clink', -3, -30, 0, scatter=dict(rate=1.5, dur=17, pitch=9, gain=9, pan=1))],
      lufs=-22, seconds=14, over=.2, loop=2.5, **SCENE)
# the open tear drinks the air of the world it is in
sound(O + 'rift', [
    S('wind/window', -6, 0, 0, cut=[0, 7]), S('wind/gale', -2, -3, 0, cut=[2, 11], pan=.4), S('rocket/launch', -12, -5, 0, cut=[1, 6], fade_in=.6, fade_out=1), S('swell/gong', -12, -7, .5, cut=[.5, 4.4], fade_in=2, fade_out=2), S('sparkle/magic', -9, -13, 0, cut=[0, 6], pan=-.4)],
      lufs=-13, seconds=6.5, over=.4, loop=1.5, **SCENE)
# a world leans on the shield
sound(O + 'hold', [
    S('fire/large', -9, -2, 0, cut=[0, 6]), S('rumble/quake', -5, 0, 0, dur=2, events=dict(count=5, gap=1.7), fade_in=.3, fade_out=.3), S('wind/gale', -7, -4, 0, cut=[1, 7], pan=.3), S('note/singing_bowl', -12, -5, 0, cut=[.2, 5], fade_in=1, fade_out=2), S('note/singing_bowl', -11, -8, 2.5, cut=[.2, 5], fade_in=1.5, fade_out=2, pan=-.4), S('break/rock', -11, -7, .4, events=dict(count=8, gap=.95, loose=.6), pan=.4), S('laser/beam', -16, -11, 0, dur=8, fade_in=.3, fade_out=.3)],
      lufs=-9, seconds=6.5, over=.5, loop=1.5, **SCENE)

main()
