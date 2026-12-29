#!/usr/bin/env python3
"""The sounds of the World Slash (Corte do Mundo), the golden cut. Not a sword: something so sharp that the world only notices after it has
passed. So a thin high edge comes first, a hole with no sound in it follows, and only then the weight of everything that was cut.
How, and what it needs: recorded.py. Seconds in the comments are the ticks of the spell (SlashRules.GOLDEN_DELAY, WorldRift.OPEN, CLOSING
and GONE): change them only together. The silver Dismantle and Orathion keep the older slash/ sounds."""
from recorded import S, air, chord, main, sound, sub

G = 'slash/golden_'


def edge(at, pitch=0, gain=0):
    """The blade itself, dry and high: what a phone plays of the cut."""
    return [S('whoosh_fast/crisp', 2 + pitch, gain, at, cut=[0, .3], fade_out=.1), S('sword/draw', 3 + pitch, gain - 2, at, seed=1, cut=[.1, .7], fade_out=.4), S('clash/sword', 5 + pitch, gain - 5, at + .01, fade_out=.3)]


# the hand is raised and the eyes leave the body: air pulled back for .7 s, then a held steel note under the drawing
sound(G + 'open', [
    S('whoosh_big/reverse', -3, 0, 0, cut=[0, 1.2], fade_out=.2), S('rise/breath', -4, -5, cut=[.3, 1.5], ends=.7), S('bass_drum/orchestral', -6, -1, .68, cut=[0, 1.2], fade_out=1), S('heart/beat', -5, -3, .72, cut=[0, .75], fade_out=.2),
    S('note/singing_bowl', -5, -7, .6, cut=[0, 2], fade_in=.15, fade_out=1.5), S('sword/draw', -7, -6, .35, seed=2, cut=[.1, 1.2], fade_out=.6)],
      lufs=-17, seconds=2.4, over=.35, fade=.8, wide=True, space='hall')
# under the hand, played again and again while the blade moves: sparks and steel on something that is not stone
sound(G + 'draw', *[[
    S('sword/draw', p, 0, 0, seed=s, cut=[.12, .42], fade_in=.02, fade_out=.16), S('knife/swish', p - 2, -4, 0, cut=[.03, .3], fade_out=.12), S('match/strike', p - 4, -9, 0, cut=[0, .3], fade_out=.15), S('gate/metal', p - 6, -13, 0, cut=[.6, .9], fade_in=.03, fade_out=.14)] for p, s in ((0, 0), (2, 1), (-2, 2))],
    lufs=-17, seconds=.34, over=.1, fade=.1)
# the line crosses at 0 s and stays; everything is drawn into it and stops at .72 s, and .08 s of nothing is left before the cut (16 ticks)
sound(G + 'line', [
    *edge(0, 2, -9), S('note/wine_glass', 5, -14, .02, cut=[0, .8], fade_out=.04), S('note/crotales', -5, -12, .02, cut=[0, .7], fade_out=.05), S('whoosh_fast/reverse', -5, 6, ends=.72, cut=[0, .7]), S('cymbal/reverse', -3, 2, cut=[.8, 1.5], ends=.72),
    S('thunder/crack', -2, -3, reverse=True, cut=[.2, .9], fade_in=.6, ends=.72), S('riser/tension', 0, -10, cut=[.2, .9], ends=.72)],
      lufs=-11, seconds=.72, over=.25, fade=.015)
# the cut, at 0 s: the edge, then from .1 s (OPEN) the sky and the stone give way, and the thunder of it rolls off for four seconds
sound(G + 'world', [
    *edge(0, -1, 8), S('whip/crack', -5, 4, 0, seed=1, cut=[0, .4], fade_out=.2),
    S('explosion/near', -5, 5, .1), S('explosion/huge', -6, 4, .11, cut=[0, 3.9], fade_out=2.2), S('break/rock', -8, 3, .1, events=dict(count=4, gap=.09, loose=.3, softer=-1.5)), S('thunder/crack', -3, 0, .06, seed=1, cut=[.12, 4], fade_out=2.6),
    S('cloth/tear', -12, 2, .08, cut=[0, 1.05], fade_out=.4), S('gate/metal', -14, -8, .3, cut=[.56, 1.8], fade_in=.2, fade_out=1.2), sub(88, 26, 1.8, 2, .1)],
      lufs=-6, seconds=4.4, over=.5, fade=1.4, space='hall')
# the wound: it breathes in the dark until 2.0 s, is drawn shut from its ends, and closes with a snap at 3.5 s (WorldRift.CLOSING and GONE)
sound(G + 'rift', [
    S('underwater/deep', -5, -4, 0, cut=[0, 3], level=[[0, -12], [.4, 0], [3.4, -3]], fade_out=.1), S('wind/window', -9, -3, 0, cut=[1, 3.2], level=[[0, -14], [.5, 0], [3.4, 2]], fade_out=.06), S('cat/purr', -14, -8, .2, cut=[0, 1.4], fade_in=.4, fade_out=.5), S('space_hum/ship', -5, -8, 0, fade_in=.4, dur=3.4, fade_out=.1),
    S('ice/crack', -7, -5, .3, seed=1, cut=[0, .4], fade_out=.2, events=dict(count=5, gap=.42, loose=.5, softer=-1)),
    S('cloth/tear', -8, -2, reverse=True, cut=[.36, 1.05], ends=3.5), S('cymbal/reverse', -6, -2, cut=[.4, 1.5], ends=3.48), S('rise/breath', -5, 0, cut=[.2, 1.5], ends=3.48), S('impact/suck', -3, 1, cut=[0, .5], ends=3.5),
    S('boom/door', -7, 4, 3.5), S('bass_drum/orchestral', -3, 2, 3.5, cut=[0, 1], fade_out=.8), S('whip/crack', -4, -2, 3.49, seed=1, cut=[0, .3], fade_out=.2)],
      lufs=-13.5, seconds=4.6, over=.45, fade=.7, space='hall')
# what was cut and has not understood it yet: it slides at .15 s, falls, and the big pieces land from 1.1 to 2.4 s with the gravel after them
sound(G + 'debris', [
    S('slide/sweep', -12, -6, .15, fade_out=.1), S('slide/panel', -10, -8, .2, fade_out=.3), S('break/rock', -5, -5, .1, events=dict(count=6, gap=.13, loose=.5, softer=-1)), S('glass/break', -3, -6, .16, events=dict(count=3, gap=.2, loose=.4, softer=-2)),
    S('heavy_drop/floor', -7, 1, 1.1, cut=[0, .7], fade_out=.3, events=dict(count=5, gap=.3, loose=.4, softer=-1)), S('break/rock', -9, 2, 1.15, seed=1, events=dict(count=5, gap=.31, loose=.4, softer=-1.4)), S('land/concrete', -7, 1, 1.12, events=dict(count=4, gap=.36, loose=.3, softer=-1)),
    S('step/gravel', -4, -4, 1.3, events=dict(count=11, gap=.17, loose=.6, softer=-1)), S('rumble/quake', -5, -7, .9, dur=1.9, fade_in=.3, fade_out=1)],
      lufs=-12.5, seconds=3.8, over=.4, fade=1, space='hall')

main()
