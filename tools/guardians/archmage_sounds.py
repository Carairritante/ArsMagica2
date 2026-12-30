#!/usr/bin/env python3
"""The sounds of the Archmage's armour: porcelain, gold and starlight, so bells and glass over a low weight, never a beast. One chord runs through
all of it: each stone that is lit is its next note (C, E, G), and the supreme magic is the whole of it. How, and what it needs: recorded.py.
Seconds in the comments are what the pictures are timed to (ArchmageScenes, ArchmageRules.DOMAIN_CLOSE): change them only together."""
from recorded import S, air, chord, main, sound, sub

A = 'archmage/'

# the circle opens at 0 s, four lights climb around him, and at .75 s they are stones and the armour is whole
sound(A + 'dress', [
    S('whoosh/airy', -3, -2, 0), S('rise/breath', 0, -4, cut=[.2, 1.5], ends=.75), S('sword/draw', -4, -9, .25, cut=[.1, .7], fade_out=.4),
    *[S('note/hand_bell', p, -8 + i, .12 + .2 * i, cut=[0, 1.4], fade_out=1.1) for i, p in enumerate((0, 4, 7))], *chord('note/hand_bell', (0, 7, 12), -2, .75, .015, cut=[0, 2], fade_out=1.7),
    S('shield/block', -5, -2, .75), S('bass_drum/orchestral', -3, 0, .75, cut=[0, 1], fade_out=.8), S('shine/sweep', 0, -7, .75)],
      lufs=-14, seconds=2.6, over=.3, fade=.9, space='hall')


def stone(p, *own):
    """The light leaves the hand at 0 s and is the stone at .28 s."""
    return [S('whoosh_fast/crisp', 2, -7, 0, cut=[0, .3], fade_out=.1), S('note/hand_bell', p, 0, .28, cut=[0, 1.6], fade_out=1.4), S('note/celesta', p, -4, .28, cut=[0, 1.2], fade_out=1), S('shine/glint', 0, -9, .27), *own]


sound(A + 'stone1', stone(0, S('fire/whoosh', 2, -5, .12, cut=[.05, .7], fade_out=.4)), lufs=-16, seconds=1.5, over=.15, fade=.6, space='hall')
sound(A + 'stone2', stone(4, S('ice/crack', 1, -6, .24, cut=[0, .3], fade_out=.2), S('dumbbell/place', -2, -6, .28)), lufs=-16, seconds=1.5, over=.15, fade=.6, space='hall')
sound(A + 'stone3', stone(7, S('splash/plunge', 2, -6, .22), S('water/drop', 3, -4, .3)), lufs=-16, seconds=1.5, over=.15, fade=.6, space='hall')
# drawn in until .3 s, and then all of it at once
sound(A + 'supreme', [
    S('whoosh_fast/reverse', 0, 0, ends=.3, cut=[0, .7]), S('cymbal/reverse', 0, -3, cut=[1.0, 1.5], ends=.3),
    S('explosion/near', -3, 4, .3), S('impact/blast', -2, 0, .3, cut=[0, 2.4], fade_out=2), S('fire/whoosh', -3, -1, .3, fade_out=1), S('thunder/crack', 0, -5, .3, cut=[.12, 1.6], fade_out=1.2), sub(110, 38, .9, 0, .3),
    *chord('note/hand_bell', (0, 4, 7, 12), 2, .3, .012, cut=[0, 3], fade_out=2.7), S('note/tubular_bell', -12, 1, .3, cut=[0, 3], fade_out=2.7)],
      lufs=-9, seconds=3.4, over=.4, fade=1.2, space='hall')
# the chord goes on humming under the doubled spells, until they are over at 6 s
sound(A + 'supreme_hum', [
    *chord('pad/strings', (-12, 0, 4), -4, .3, 0, dur=5.6, fade_in=.8, fade_out=1), *chord('note/singing_bowl', (-5, 0), 0, .4, 1.9, cut=[0, 4], fade_in=.3, fade_out=2), S('sparkle/magic', 0, -8, .5, cut=[0, 5.4], fade_in=.6, fade_out=1), S('fire/large', 0, -9, .3, cut=[1, 6.6], fade_in=.5, fade_out=1)],
      lufs=-20, seconds=6.1, over=.1, fade=.8, space='hall')
# it lets go of him: the chord falls and goes out
sound(A + 'supreme_end', [
    *[S('note/hand_bell', p, -3 - i, .11 * i, cut=[0, 1.4], fade_out=1.2) for i, p in enumerate((12, 7, 4, 0))], S('whoosh/airy', -5, -2, 0), S('sigh/person', -3, -12, .1, lowpass=4000, fade_out=.4), S('downlifter/tape', -3, -13, 0)],
      lufs=-17, seconds=1.7, over=.15, fade=.7, space='hall')
# the blow at .08 s, and the night runs up from the ground until it shuts overhead at .75 s
sound(A + 'domain', [
    S('explosion/huge', -5, 3, .08, cut=[0, 3.4], fade_out=2.4), S('boom/wide', -3, 2, .08), S('whoosh_big/deep', -4, 0, .08), S('ice/crack', -6, -4, .12, events=dict(count=5, gap=.12, loose=.3)), S('cymbal/reverse', -2, -2, cut=[.7, 1.5], ends=.75), sub(80, 30, 1.6, 0, .08),
    S('boom/door', -8, 2, .75), *chord('note/tubular_bell', (-12, -5, 0), 2, .75, .02, cut=[0, 4], fade_out=3.6), S('gong/hit', -5, -5, .75, cut=[0, 4], fade_out=3.4)],
      lufs=-9, seconds=4.8, over=.45, fade=1.5, space='cathedral')
# what the night sounds like from inside, from when it is shut until it breaks at 10 s
sound(A + 'domain_hum', [
    S('space_hum/ship', -2, -2, .5, dur=9.3, fade_in=1, fade_out=.3), *chord('pad/strings', (-24, -12, -5), -3, .7, 0, dur=9.1, fade_in=1.6, fade_out=.4), *chord('note/singing_bowl', (-12, -5, 0), -1, 2.2, 2.4, cut=[0, 5], fade_in=.4, fade_out=2.5), S('sparkle/magic', -5, -9, 1.2, cut=[0, 8.6], fade_in=1, fade_out=.4)],
      lufs=-19, seconds=9.9, over=.2, fade=.4, space='cathedral')
# the stars are drawn in until .9 s; then the sky breaks, and its panes ring as they fall
sound(A + 'domain_close', [
    S('rise/breath', -3, 0, cut=[.4, 1.5], ends=.9), S('cymbal/reverse', -3, -1, cut=[.6, 1.5], ends=.9), S('riser/snatch', 0, -8, ends=.9),
    S('break/glass', -5, 4, .9), S('glass/break', -4, 3, .9, events=dict(count=5, gap=.13, loose=.5, softer=-2)), S('ice/crack', -5, 1, .9, seed=1), S('explosion/near', -6, 2, .9), S('bass_drum/orchestral', -4, 2, .9, cut=[0, 1.2], fade_out=1), sub(75, 30, 1, -2, .9),
    S('glass/tap', 3, -8, 1.2, events=dict(count=10, gap=.12, loose=.6, softer=-1)), *chord('note/hand_bell', (12, 0), -7, 1.0, .25, cut=[0, 2], fade_out=1.8)],
      lufs=-10, seconds=3.4, over=.35, fade=1, space='hall')
# four ways to strike. fire: it falls for .14 s and bursts
sound(A + 'fire', [
    S('whoosh_fast/heavy', 0, -2, 0, cut=[0, .2]), S('fire/whoosh', 0, 3, .1, fade_out=.6), S('explosion/near', 0, 2, .14), S('explosion/small', -2, -1, .14), S('fire/camp', 0, -6, .3, cut=[2, 3.2], fade_in=.1, fade_out=.8)],
      lufs=-12, seconds=1.4, over=.35, fade=.6)
# earth: crystal breaks out of the ground
sound(A + 'earth', [
    S('break/rock', -3, 3, 0, events=dict(count=3, gap=.05, softer=-2)), S('ice/crack', -3, 2, 0, seed=1), S('heavy_drop/floor', -4, 0, .02, cut=[0, .7], fade_out=.4), S('glass/clink', -3, -5, .06, cut=[0, .9], fade_out=.7), S('note/crotales', -8, -10, .05, cut=[0, 1], fade_out=.9), sub(95, 40, .5, 0)],
      lufs=-12, seconds=1.3, over=.35, fade=.5)
# tide: it closes around them and climbs
sound(A + 'tide', [
    S('splash/big', -1, 3, 0), S('splash/plunge', -4, 0, .03), S('whoosh/spin', -1, -2, 0), S('waves/rocks', 1, -3, .05, cut=[3, 4.3], fade_in=.05, fade_out=.9), S('water/drop', 1, -7, .5, events=dict(count=5, gap=.1, loose=.6, softer=-1))],
      lufs=-12, seconds=1.4, over=.3, fade=.6)
# the end: everything is swallowed until .4 s, and it snaps open
sound(A + 'end', [
    S('impact/suck', -4, 1, cut=[0, .5], ends=.4), S('whoosh_fast/reverse', -7, 2, ends=.4, cut=[0, .7]), S('note/wine_glass', -7, -10, reverse=True, cut=[0, .5], ends=.4),
    S('whip/crack', -5, 1, .4, cut=[0, .4], fade_out=.2), S('boom/door', -6, 4, .4), S('explosion/near', -7, 2, .4), S('cloth/tear', -9, -3, .4, cut=[0, .7], fade_out=.4), sub(85, 28, .8, 1, .4)],
      lufs=-11, seconds=1.5, over=.45, fade=.6)
# a blow against the plates: hard and dry, then glass
sound(A + 'guard', [
    S('shield/block', 0, 2, 0), S('hit/metal', -3, -5, 0, fade_out=.4), S('glass/clink', 0, -5, .01, cut=[0, .7], fade_out=.5), S('note/hand_bell', 7, -8, .01, cut=[0, .8], fade_out=.7)],
      lufs=-15, seconds=.8, over=.2, fade=.4)
# only for himself: the domain can be opened again
sound(A + 'ready', [
    *[S('note/celesta', p, -i, .09 * i, cut=[0, 1.2], fade_out=1) for i, p in enumerate((0, 7, 12))], S('shine/glint', 0, -8, .15), S('heal/glow', 0, -10, 0)],
      lufs=-18, seconds=1.4, over=.1, fade=.6, space='hall')

main()
