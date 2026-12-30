#!/usr/bin/env python3
"""What is heard in one shot of one of Orathion's scenes and nowhere else. A sound here is as long as its shot: it starts on the cut, its hits
are on the ticks of the scene written above it (20 a second), and what swells stops dead where the picture does. Change them only together
with the scene. Seen from space there is no air, so the worlds are heard from inside, low and dull; on the disc everything is close and dry.
What has a note is in D, like the music of the scenes (orathion_music.py). How, and what it needs: recorded.py."""
from recorded import S, air, chord, main, sound, sub

O = 'orathion/scene/'
FAR = dict(wide=True, space='cathedral')
NEAR = dict(wide=True, space='hall')
D, A, F = 2, 9, 6       # semitones above C: the notes of its chord


def held(ends, gain=0):
    """What is drawn in and stops at `ends`."""
    return [S('rise/breath', -4, gain, cut=[0, 1.5], ends=ends), S('cymbal/reverse', -7, gain - 3, cut=[.3, 1.5], ends=ends, pan=.3)]


# ================================================================ the arrival

# 262 to 366: what eleven planets had left runs to one point of the sky, thread by thread and faster, and stops at 5.15 s
sound(O + 'assemble', [
    S('pass/air', -5, -3, 0, cut=[0, 1.1], fade_out=.3, events=dict(count=11, gap=.62, faster=.9, loose=.2, softer=.7), pan=-.7), S('whoosh/airy', -7, -4, .3, events=dict(count=10, gap=.6, faster=.9, loose=.2, softer=.7), pan=.7),
    S('note/wine_glass', D - 12, -10, 0, cut=[0, 3], fade_in=1, fade_out=1, events=dict(count=2, gap=2)), S('note/wine_glass', A - 12, -9, 2.2, cut=[0, 2.9], fade_in=1.2, fade_out=.04), S('note/crotales', D - 12, -14, .5, cut=[0, .8], fade_out=.6, events=dict(count=12, gap=.55, faster=.88, softer=.8), pan=.3),
    S('fire/large', -8, -6, 1, cut=[.5, 4.65], level=[[0, -20], [4.1, 2]], fade_out=.04), S('rumble/quake', -9, -2, 0, dur=5.1, level=[[0, -20], [5.05, 2]], fade_out=.04), S('rocket/launch', -9, -4, 1, cut=[.4, 3], level=[[0, -20], [4.1, 0]], fade_out=.04), S('heart/beat', -7, -3, .4, cut=[0, .75], events=dict(count=6, gap=1.05, faster=.88, softer=1.2)),
    *held(5.15, 1)],
      lufs=-11, seconds=5.2, over=.4, fade=.03, **FAR)
# 366 to 470: the point bursts, and gold finds its place on him plate by plate, the last at 4.8 s (462)
sound(O + 'formed', [
    S('explosion/huge', -8, 2, 0, cut=[0, 2.4], fade_out=1.8), S('gong/hit', -10, -2, 0, cut=[0, 4], fade_out=3), S('whip/crack', -8, -1, 0, cut=[.19, .5]), sub(82, 26, 1.8, -1),
    S('anvil/strike', -10, -4, .55, cut=[0, .7], fade_out=.5, events=dict(count=9, gap=.6, faster=.93, loose=.25, softer=.4), pan=-.6), S('gate/metal', -10, -5, .8, cut=[1.25, 1.9], fade_out=.3, events=dict(count=7, gap=.66, faster=.93, loose=.2, softer=.4), pan=.6), S('dumbbell/place', -11, -4, .7, events=dict(count=8, gap=.6, faster=.94, loose=.25, softer=.3), pan=.2), S('sword/draw', -8, -8, .4, cut=[.05, .8], fade_out=.4, events=dict(count=5, gap=.9, faster=.9, loose=.2), pan=-.3),
    S('swell/gong', -12, -7, .8, cut=[.4, 3.6], fade_in=1.4, fade_out=1), S('boom/door', -9, 2, 4.78), S('note/tubular_bell', D - 24, -2, 4.8, cut=[0, 3], fade_out=2.4), S('gong/hit', -12, -3, 4.8, cut=[0, 2.4], fade_out=2)],
      lufs=-9, seconds=7.2, over=.45, fade=1.4, **FAR)

# ================================================================ the planet

# 88 to 144: his strength runs into one hand, the fingers close on a world the size of a fist at 1.95 s (127)
sound(O + 'grip', [
    S('zap/laser', -12, -10, .1, events=dict(count=6, gap=.32, faster=.9, loose=.4), pan=-.5), S('fire/whoosh', -6, -5, .1, cut=[.05, 1.1], fade_in=.3, fade_out=.3, events=dict(count=3, gap=.55, softer=1)), S('gate/metal', -14, -5, .3, cut=[.56, 1.7], fade_in=.3, fade_out=.3), S('swell/gong', -8, -3, cut=[1.2, 3], fade_in=.8, ends=1.93), *held(1.93, 0),
    S('leather/grab', -11, 1, 1.9, events=dict(count=3, gap=.09, softer=-2)), S('knuckles/crack', -10, 1, 1.95, cut=[0, .7], fade_out=.2), S('break/rock', -9, 1, 1.95, events=dict(count=5, gap=.08, softer=-2)), S('explosion/near', -8, 1, 1.95), S('glass/break', -10, -5, 1.97), sub(96, 30, 1.1, 0, 1.95)],
      lufs=-9.5, seconds=3.6, over=.45, fade=.9, **FAR)
# 189 to 251: a world is lifted over his head on ropes that sing, his arms take fire at 1.8 s, and at 2.5 s (239) he throws it
sound(O + 'throw', [
    S('gate/metal', -16, -3, 0, cut=[.56, 2.2], fade_in=.3, fade_out=.3), S('chain/rattle', -11, -6, .1, events=dict(count=3, gap=.6, softer=1), pan=-.4), S('swing/creak', -14, -4, .3, cut=[.3, 1.6], fade_in=.3, fade_out=.2, pan=.4), S('rumble/quake', -7, -2, 0, dur=2.45, level=[[0, -14], [2.4, 1]], fade_out=.03),
    S('match/strike', -9, -1, 1.8, pan=[-.6, .6]), S('fire/large', -5, 0, 1.85, cut=[.4, 3.4], fade_in=.1, fade_out=1.6), *held(2.47, 1)[:1],
    S('explosion/huge', -6, 3, 2.5, cut=[0, 2.4], fade_out=1.8), S('whoosh_big/thump_deep', -7, 3, 2.4), S('pass/jet', -8, 0, 2.5, cut=[1.0, 2.8], fade_out=1.4, bend=[[0, 2], [2, -7]]), S('whip/crack', -8, 0, 2.5, seed=1, cut=[.19, .5]), sub(90, 26, 1.6, 0, 2.5)],
      lufs=-8.5, seconds=5.4, over=.45, fade=1.4, **FAR)
# 254 to 304: he goes backwards into the tear with his arms still burning; gold runs off them and rings where it falls
sound(O + 'flee', [
    S('fire/large', -4, 0, 0, cut=[1, 3.8], fade_in=.3, fade_out=.8), S('fire/camp', -5, -3, 0, cut=[0, 2.6], fade_out=.6, pan=-.4), S('metal/drop', -8, -8, .4, events=dict(count=4, gap=.55, loose=.5), pan=.5), S('gate/metal', -18, 0, .3, cut=[.56, 2], fade_in=.3, fade_out=.8), S('gasp/breath', -15, 0, .5, reverse=True, lowpass=2200, events=dict(count=2, gap=1.0)),
    S('boom/heavy', -8, -4, .5, events=dict(count=3, gap=.7, softer=-2)), S('wind/window', -7, -4, .4, cut=[1, 3.6], level=[[0, -14], [2, 0]], fade_out=.4), S('cloth/flag', -9, -5, .2, seed=1, events=dict(count=3, gap=.7), pan=.3)],
      lufs=-13, seconds=3.0, over=.35, fade=.6, **FAR)
# 315 to 357: the planet comes down on whoever looks, goes past at 1.5 s (345), and the cut takes the sound with it
sound(O + 'falling', [
    S('rocket/launch', -6, 0, 0, cut=[1.2, 2.7], level=[[0, -12], [1.5, 4], [2.1, 0]], fade_in=.1, fade_out=.03), S('pass/jet', -7, 3, .3, cut=[.45, 1.7], fade_in=.5, fade_out=.1, pan=[-.3, .3], bend=[[0, 2], [1.2, 1], [1.5, -4]]), S('fire/large', -6, 0, 0, cut=[1, 3], level=[[0, -8], [1.5, 3]], fade_out=.03), S('wind/gale', -2, -1, 0, cut=[2, 4], level=[[0, -10], [1.5, 3]], fade_out=.03),
    S('break/rock', -10, -2, .3, events=dict(count=6, gap=.26, loose=.4, softer=1), pan=.5), S('train/pass', -14, 0, .5, cut=[.3, 1.3], fade_in=.6, fade_out=.1), S('rumble/quake', -6, 0, 0, dur=2.08, level=[[0, -10], [1.5, 3]], fade_out=.03), S('whoosh_big/jet', -7, 2, 1.1)],
      lufs=-8, seconds=2.1, over=.45, fade=.03, **NEAR)
# 357 to 497: under it. A roar that is still far, the stones of the disc that begin to walk, one heart; the last look at home from 4.8 s (453)
sound(O + 'below', [
    S('thunder/roll', -8, -3, 0, cut=[0, 6.5], fade_in=.5, fade_out=1), S('wind/open', -4, -1, 0, cut=[0, 8.8], level=[[0, -8], [4.8, 0], [5.2, -7], [7, -6]], fade_out=.3), S('rocket/launch', -14, -2, 0, cut=[.4, 3.5], level=[[0, -14], [4.6, 0], [5.2, -10], [7, -6]], fade_in=.5, fade_out=.3, lowpass=700), S('rumble/quake', -10, -1, 0, dur=6.9, level=[[0, -12], [4.7, 0], [5.2, -7], [6.8, -2]], fade_out=.3),
    S('step/pebbles', -3, -11, .6, events=dict(count=16, gap=.4, loose=.7, softer=.3), pan=.5), S('break/rock', -8, -11, 1.2, events=dict(count=6, gap=.95, loose=.7, softer=.8), pan=-.6), S('cloth/flag', -1, -9, .1, seed=1, events=dict(count=6, gap=1.0, loose=.4, softer=.5), pan=-.3),
    S('heart/beat', -3, 3, .5, cut=[0, .75], events=dict(count=7, gap=.93, faster=.985)), S('gasp/breath', -3, -9, .55, cut=[0, .7], fade_out=.2), S('breath/pant', -4, -14, 4.9, cut=[0, 1.8], fade_in=.2, fade_out=.5), S('note/wine_glass', D - 12, -13, 4.8, cut=[0, 2.1], fade_in=.5, fade_out=.6)],
      lufs=-15, seconds=7.0, over=.45, fade=.25, **NEAR)
# 497 to 561: a breath, the foot planted at .75 s (512), a ring drawn round it, the mana climbing the arms from 1.5 s, and all of it alight at 2.45 s (546)
sound(O + 'brace', [
    S('gasp/breath', -2, -2, .05, cut=[0, .7], fade_out=.1), S('land/concrete', -5, 3, .74), S('boom/heavy', -5, 0, .75), S('step/gravel', -4, -3, .8, events=dict(count=4, gap=.1, softer=-2)), S('sword/draw', -4, -7, .85, cut=[.05, 1.1], fade_out=.3, pan=[-.6, .6]),
    S('zap/laser', -8, -10, 1.45, events=dict(count=7, gap=.17, faster=.9, loose=.3, softer=1), pan=.4), S('magic/cast', -2, -2, ends=2.44, cut=[0, .95], fade_in=.4, fade_out=.03), S('rise/air', -2, 0, cut=[0, 1.2], ends=2.44),
    S('explosion/near', -4, 2, 2.45), S('magic/cast', 1, 1, 2.45, cut=[.1, 1.2], fade_out=.6), *chord('note/hand_bell', (D - 12, A - 12), -5, 2.46, .02, cut=[0, 2], fade_out=1.7)],
      lufs=-10.5, seconds=4.2, over=.35, fade=1, **NEAR)
# 561 to 627: both worlds from far away and nothing between them but one person. No air: a sound as low as they are large, that leans in and stops
sound(O + 'worlds', [
    S('ship_horn/blast', -20, -1, 0, cut=[.2, 1.6], fade_in=1.4, fade_out=.6, lowpass=900), S('underwater/deep', -7, -2, 0, cut=[0, 3], fade_in=.3, fade_out=.05), S('space_hum/ship', -9, 0, 0, dur=3.25, fade_in=.3, fade_out=.04), S('brass/low', -12 + D, -2, .2, level=[[0, -12], [3, 3]], fade_in=1, fade_out=.04), S('swell/gong', -14, -1, cut=[.8, 3.4], fade_in=1.4, ends=3.26),
    S('gate/metal', -22, -4, .4, cut=[.56, 1.8], fade_in=.8, fade_out=.8, lowpass=1400, pan=.5), S('note/wine_glass', A - 12, -14, .6, cut=[0, 2.6], fade_in=1.2, fade_out=.04), S('rumble/quake', -12, 1, 0, dur=3.25, level=[[0, -8], [3.2, 2]], fade_out=.04), sub(38, 58, 3.2, -4, decay=9)],
      lufs=-12.5, seconds=3.3, over=.6, fade=.03, **FAR)
# 627 to 693: back in the storm. The arms go up, light leaves them at .6 s (639), opens over the disc at 2.3 s (673), and there is one held breath before the blow at 3.3 s
sound(O + 'raise', [
    S('wind/gale', -2, -3, 0, cut=[2, 5.2], level=[[0, -2], [2.4, -5], [3.25, 3]], fade_in=.05, fade_out=.03), S('cloth/flag', 1, -5, 0, seed=1, events=dict(count=5, gap=.5, faster=.9), pan=-.4), S('gasp/breath', -5, -4, .1, cut=[.1, .8], fade_out=.2),
    S('laser/beam', -9, -2, .6, dur=2.6, fade_in=.03, fade_out=.1), S('magic/cast', -3, 1, .55, cut=[.1, 1.1], fade_out=.6), S('explosion/small', -6, 1, .6),
    S('glass/tap', -3, 0, 1.7, events=dict(count=13, gap=.1, faster=.94, loose=.2, softer=.6), pan=[-.6, .6]), S('explosion/near', -4, 1, 2.3), *chord('note/singing_bowl', (D - 12, A - 12), -2, 2.3, 0, cut=[0, 1.6], fade_out=.5), *held(3.27, 1)],
      lufs=-10, seconds=3.3, over=.35, fade=.03, **NEAR)

# ================================================================ the cut

# 0 to 97: the hands of mana close on the world (2.0 s to 2.9 s) and lean on it, until it hits at 4.85 s
sound(O + 'press', [
    S('ship_horn/blast', -20, -3, 0, cut=[.2, 1.5], fade_in=1, fade_out=.8, lowpass=900), S('space_hum/ship', -9, -1, 0, dur=4.8, fade_in=.3, fade_out=.04), S('whoosh_big/gust', -12, -1, 1.0), S('gate/metal', -18, -1, 1.7, cut=[.56, 2.0], fade_in=.4, fade_out=.8), S('leather/grab', -14, 0, 2.1, events=dict(count=4, gap=.22, softer=1)),
    S('break/rock', -13, 1, 2.9, events=dict(count=9, gap=.24, faster=.93, loose=.4, softer=.4), pan=.4), S('explosion/near', -11, 0, 2.9), S('tree/fall', -14, -4, 3.0, cut=[.4, 1.6], fade_in=.3, fade_out=.04), S('rumble/quake', -9, 1, 0, dur=4.8, level=[[0, -14], [2.9, -4], [4.78, 3]], fade_out=.03), S('brass/low', -12 + D, -3, 2.4, level=[[0, -10], [2.4, 3]], fade_in=.8, fade_out=.04), *held(4.83, 0)],
      lufs=-10.5, seconds=4.85, over=.5, fade=.03, **FAR)
# 98 to 187: somebody who has done this before stands with their hands on their back. The storm is dull behind them, one slow heart; at 3.15 s (161) a hand opens
sound(O + 'watch', [
    S('thunder/roll', -7, -4, 0, cut=[0, 4.8], fade_in=.1, fade_out=.4, lowpass=700), S('wind/open', -5, -3, 0, cut=[1, 6.6], fade_in=.1, fade_out=.3), S('rocket/launch', -14, -6, 0, cut=[.6, 2.6], fade_in=.1, fade_out=.3, lowpass=500), S('cloth/flag', -3, -4, .1, seed=1, events=dict(count=4, gap=1.05, loose=.3), pan=.4),
    S('heart/beat', -6, 3, .35, cut=[0, .75], events=dict(count=4, gap=1.15)), S('hail/roof', -8, -14, .2, cut=[0, 3], fade_in=.3, fade_out=.6), S('leather/grab', -4, -5, 3.0), S('knuckles/crack', -3, -2, 3.15, cut=[0, .6], fade_out=.2), S('match/strike', -4, -8, 3.4, fade_out=.3), S('note/crotales', D - 12, -14, 3.45, cut=[0, 1], fade_out=.8), S('sigh/person', -4, -7, 1.9, fade_out=.4, lowpass=3000)],
      lufs=-15, seconds=4.45, over=.45, fade=.15, **NEAR)
# 187 to 253: every thread of mana on the disc goes to that hand, faster and higher, and is shut in it at 3.2 s
sound(O + 'draw', [
    S('pass/air', -2, -1, 0, cut=[0, .9], fade_out=.2, events=dict(count=12, gap=.42, faster=.88, loose=.2, softer=.7), pan=-.7), S('whoosh_fast/sleeve', -4, -3, .2, events=dict(count=11, gap=.4, faster=.88, loose=.2, softer=.7), pan=.7), S('heal/glow', -9, -3, .1, cut=[0, 1.1], fade_in=.3, fade_out=.3, events=dict(count=2, gap=.9, softer=1)),
    *[S('note/wine_glass', p, -9 + i, .2 + .75 * i, cut=[0, 3 - .75 * i], fade_in=.4, fade_out=.04) for i, p in enumerate((D - 12, A - 12, D, F))], S('rumble/quake', -6, -2, 0, dur=3.15, level=[[0, -14], [3.1, 3]], fade_out=.03), S('fire/large', -2, -5, .4, cut=[.5, 3.3], level=[[0, -14], [2.7, 2]], fade_out=.03), S('riser/shepard', -5, -12, cut=[.7, 3.7], ends=3.18), *held(3.2, 1)[:1], S('thump/soft', -6, 5, 3.2)],
      lufs=-11, seconds=3.6, over=.35, fade=.3, **NEAR)
# 257 to 268: it leaves the hand and is gone before it is heard
sound(O + 'fling', [
    S('whoosh_fast/heavy', -4, 3, 0, cut=[0, .35]), S('sword/swing', -4, 0, 0), S('whip/crack', -5, 1, .04, cut=[.19, .5]), S('boom/heavy', -4, 0, .02), S('pass/jet', -2, -2, .04, cut=[1.0, 1.6], fade_out=.3, bend=[[0, 0], [.6, 6]]), S('impact/suck', -2, 1, cut=[0, .3], ends=.52)],
      lufs=-9, seconds=.55, over=.35, fade=.02, **NEAR)
# a planet is cut, 1.0 s to .5 s after the last one: the edge, .08 s in which nothing has understood it, and the stone
sound(O + 'planet_cut', *[[
    S('sword/draw', p, 1, 0, seed=s, cut=[.12, .8], fade_out=.4), S('whoosh_fast/crisp', p - 3, 2, 0, cut=[0, .3], fade_out=.1), S('whip/crack', p - 7, 2, 0, seed=s % 2, cut=[.15, .5], fade_out=.2), S('explosion/huge', -5 - s, 3, .08, cut=[0, 1.6], fade_out=1.2), S('explosion/near', -7 - s, 2, .08), S('break/rock', -11 + s, 2, .09, seed=s, events=dict(count=6, gap=.09, loose=.4, softer=-1.4), pan=(-.4, .4, 0)[s]),
    S('cloth/tear', -14, 0, .1, cut=[0, 1], fade_out=.4), S('fire/whoosh', -9, -3, .15, cut=[.05, 1.1], fade_out=.6), S('gate/metal', -14 - s, -8, .15, cut=[.56, 1.3], fade_out=.6), sub(86 - 6 * s, 26, 1.1, 0, .08)] for s, p in enumerate((3, 5, 1))],
      lufs=-8, seconds=2.0, over=.45, fade=.9, **FAR)
# 368 to 416: six pieces of a world that go apart without a sound. Dust, one heart at 1.25 s (393), and everything is drawn in until 2.4 s
sound(O + 'hush', [
    S('note/wine_glass', D - 24, -7, 0, cut=[0, 1.3], fade_in=.3, fade_out=.3), S('glass/clink', -3, -13, .1, scatter=dict(rate=7, rate_to=2, dur=1.8, pitch=9, gain=9, pan=1)), S('swell/air', -9, -5, 0, fade_in=.4, fade_out=.6), S('heart/beat', -6, 6, 1.25, cut=[0, .75]), S('impact/suck', -8, 4, cut=[0, .8], ends=2.39), S('rise/breath', -7, 4, cut=[.6, 1.5], ends=2.39)],
      lufs=-19, seconds=2.4, over=.4, fade=.02, **FAR)
# 416: it explodes. The flash at 0 s, the blow itself at .25 s (the picture stands still until then), the wave goes past at 1.1 s and pieces of a world go by until 4 s
sound(O + 'burst', [
    S('thunder/crack', 0, 1, 0, seed=1, cut=[.12, .7], fade_out=.3), S('explosion/huge', -10, 5, .25), S('explosion/huge', -4, 2, .27, cut=[0, 3], fade_out=2, pan=.3), S('thunder/crack', -9, 1, .25, seed=2, cut=[.12, 3.6], fade_out=2.2, pan=-.3), S('gong/hit', -16, 0, .25, cut=[0, 4], fade_out=2.6),
    S('whoosh_big/deep', -9, 3, .7), S('pass/jet', -10, 0, .8, cut=[.8, 2.6], fade_in=.2, fade_out=1.4, pan=[-.7, .7]), S('whoosh/low', -4, -3, 1.4, events=dict(count=8, gap=.36, loose=.6, softer=-1.2), pan=-.6), S('break/rock', -13, 1, .4, events=dict(count=9, gap=.36, loose=.6, softer=-1.5), pan=.5), S('glass/clink', -6, -12, 1.6, scatter=dict(rate=14, rate_to=2, dur=4.5, pitch=10, gain=10, pan=1)),
    sub(70, 20, 4, 2, .25), sub(150, 40, .7, 0, .25)],
      lufs=-6.5, seconds=7.5, over=.55, fade=2, **FAR)
# 458 and on: what is left of it burns up over the disc like rain, and somebody breathes out
sound(O + 'embers', [
    S('fire/camp', -2, -2, 0, cut=[0, 5.6], fade_in=.5, fade_out=2), S('pass/air', -6, -4, .2, events=dict(count=6, gap=.8, loose=.6, softer=-1.2), pan=.6), S('explosion/distant', -4, -4, .5, events=dict(count=3, gap=1.5, loose=.4, softer=-3), cut=[0, 1.4], pan=-.5), S('step/pebbles', -4, -9, .6, events=dict(count=9, gap=.5, loose=.8, softer=-1), pan=-.4), S('wind/open', 0, -8, 0, cut=[0, 6], fade_in=.6, fade_out=2), S('sigh/person', -1, -1, .55, fade_out=.5, lowpass=5000), S('note/wine_glass', D - 12, -13, .3, cut=[0, 3], fade_in=.8, fade_out=1.6)],
      lufs=-17, seconds=6.0, over=.25, fade=1.8, **NEAR)

# ================================================================ after it

# 64 to 124: the wound of the world closes; at 2.2 s (108) it has a pulse of its own again
sound(O + 'mend', [
    S('pad/air', D - 12, -4, 0, fade_in=1.2, fade_out=1.5), S('stream/trickle', -3, -12, 0, cut=[0, 4], fade_in=1, fade_out=1.4), S('forest/morning', -1, -12, .8, cut=[1, 5], fade_in=1, fade_out=1.4), S('heal/glow', -7, 0, .9), S('step/pebbles', -6, -12, .1, reverse=True, events=dict(count=9, gap=.24, faster=.92, softer=.6), pan=.4), S('heart/beat', -7, 3, 2.18, cut=[0, .75], events=dict(count=2, gap=1.1, softer=-4)), *chord('note/hand_bell', (D - 12, A - 12, D), -6, 2.2, .06, cut=[0, 2.4], fade_out=2), S('shine/air', -5, -8, 2.1)],
      lufs=-15.5, seconds=5.0, over=.25, fade=1.4, **FAR)
# 446 to 512: him, alone in the dark, with what is left of his arms: gold that cools and ticks, a breath that goes in with trouble, twice
sound(O + 'wounded', [
    S('gasp/breath', -16, 1, .3, reverse=True, lowpass=2400, events=dict(count=2, gap=1.6)), S('gate/metal', -20, -1, .2, cut=[.56, 1.8], fade_in=.6, fade_out=1.2), S('fire/camp', -6, -6, 0, cut=[0, 4], fade_in=.4, fade_out=1.4, pan=-.3), S('metal/drop', -10, -10, .9, events=dict(count=3, gap=.9, loose=.5, softer=-2), pan=.5), S('glass/clink', -7, -14, .2, events=dict(count=8, gap=.4, loose=.7)), S('wind/mountain', -9, -5, 0, cut=[0, 4], fade_in=.6, fade_out=1.2), S('heart/beat', -10, 0, 1.2, cut=[0, .75], events=dict(count=2, gap=1.6))],
      lufs=-17, seconds=4.4, over=.4, fade=1.2, **FAR)

main()
