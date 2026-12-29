#!/usr/bin/env python3
"""The Life Guardian's sounds: a heart, harps, a choir of breaths and strings, and thorns. How, and what it needs: recorded.py."""
from recorded import S, air, chord, main, sound, sub

G, M = 'guardian/life/', 'mob/lifeguardian/'

LUB = dict(cut=[0, .34]) # one beat of the recorded heart

# the heart of the arena
sound(G + 'beat', [
    S('heart/beat', -4, 0, 0, cut=[0, .75]), S('bass_drum/orchestral', -2, -1, .02, cut=[0, 1.2], fade_out=.9), S('bass_drum/orchestral', 1, -4, .26, seed=1, cut=[0, .9], fade_out=.7), S('note/singing_bowl', -5, -7, .02, cut=[0, 1.4], fade_out=1.2), S('whoosh/low', 2, -8, 0, cut=[.05, 1], fade_out=.5)],
      lufs=-8, seconds=1.8, space='hall', over=.5)
sound(G + 'bloom', *[[
    *chord('note/harp', (0, 4, 7, 12) if s else (0, 5, 9, 12), -4, .04, .05, cut=[0, 1.4], fade_out=1), S('twigs/snap', -4, -4, 0, cut=[0, .5]), S('leather/grab', 0, -5, 0), S('explosion/small', -7, -3, 0), S('step/leaves', 0, -9, .05, seed=s)] for s in (0, 1)],
    lufs=-10.5, seconds=1.6)
sound(G + 'caught', [
    S('floor/creak', -4, -3, 0, cut=[.4, 1.0]), S('whip/crack', -3, -1, 0, cut=[.18, .7], fade_out=.2), S('scream/person', -6, -7, .05, cut=[.2, .7], fade_out=.4, lowpass=3000), S('heart/beat', -1, 0, .3, events=dict(count=2, gap=.8), **LUB), S('note/singing_bowl', 1, -6, .1, cut=[0, 2], fade_out=1.4), S('leather/grab', -5, -2, .02)],
      lufs=-10, seconds=2.3)
sound(G + 'feather', *[[
    S('wings/flap', -8, 0, 0, seed=s, cut=[0, .4], fade_out=.2), S('whoosh_fast/crisp', -1, -1, 0), S('swish/soft', 0, -3, .1), S('note/harp', 7 + 5 * s, -9, .05, cut=[0, 1.2], fade_out=1), S('whoosh/airy', -3, -4, .15)] for s in (0, 1)],
    lufs=-11, seconds=1.4)
# it breathes in and calls: 1.1 s, and its children are there
sound(G + 'call', [
    S('rise/breath', 2, 0, cut=[0, 1.5], ends=1.12), S('note/harp', 0, -4, reverse=True, cut=[0, 1.0], fade_in=.6, ends=1.12), S('pad/strings', 0, -3, 0, cut=[0, 1.12], fade_in=.8, fade_out=.05), S('gasp/breath', -6, -3, .1), S('heart/beat', -3, -1, .1, events=dict(count=2, gap=.45), **LUB)],
      lufs=-11, seconds=1.25, fade=.06)
# its wings meet
sound(G + 'clap', [
    S('wings/flap', -10, 0, 0, cut=[0, .4], fade_out=.2), S('explosion/near', -4, -2, 0), S('whoosh_big/cape', 1, -1, 0), S('leather/grab', -5, -2, 0), S('bass_drum/orchestral', 2, -3, 0, cut=[0, .8], fade_out=.6), S('cloth/flag', -5, -4, .08, cut=[.1, .7], fade_out=.3), S('step/leaves', -1, -9, .1, scatter=dict(rate=14, dur=.8, pitch=4, gain=8))],
      lufs=-8.5, seconds=1.5, space='hall')
# one gulp of the red thread
sound(G + 'drink', *[[
    S('heart/beat', -1 + s, 0, 0, **LUB), S('leather/grab', -6 + s, -3, .02), S('note/harp', -10 + 2 * s, -7, 0, cut=[0, .7], fade_out=.5), S('gasp/breath', -4, -8, .05, reverse=True, cut=[0, .5])] for s in (0, 1)],
    lufs=-12, seconds=.75)
# five beats, faster and faster, until 1.9 s, under what swells
sound(G + 'gather', [
    S('heart/beat', -3, 0, .1, events=dict(count=5, gap=.55, faster=.86, softer=1), **LUB), S('bass_drum/orchestral', -1, -4, .1, cut=[0, .4], fade_out=.2, events=dict(count=5, gap=.55, faster=.86, softer=1)), S('note/harp', 0, -5, reverse=True, cut=[0, 2.2], fade_in=1.2, ends=2.6), S('rise/breath', -2, 3, cut=[0, 1.5], ends=2.6), S('pad/strings', 0, -2, 0, cut=[0, 2.4], fade_in=1.8, fade_out=.1), S('pad/strings', 7, -7, 0, cut=[0, 2.4], fade_in=1.8, fade_out=.1)],
      lufs=-9.5, seconds=2.7, space='hall', fade=.08)
sound(G + 'open', [
    S('heart/beat', -7, 1, 0, cut=[0, .5]), S('bass_drum/orchestral', -4, 0, 0, cut=[0, 1.8], fade_out=1.2), S('explosion/near', -5, -2, 0), *chord('pad/strings', (-12, -5, 4), -5, 0, 0, fade_out=1.4), *chord('note/harp', (0, 4, 7, 12), -5, .03, .07, cut=[0, 2.6], fade_out=1.8), S('crowd/cheer', -9, -11, 0, cut=[.1, 2], fade_in=.1, fade_out=1.4, lowpass=2400), S('wings/flap', -13, -4, .1, cut=[0, .4], fade_out=.2)],
      lufs=-7, seconds=3.8, space='cathedral')
# it opens to be born again; each beat after that is a `grow` of its own, higher and higher, and `reborn` ends it
sound(G + 'renew', [
    S('heart/beat', -3, 0, 0, **LUB), S('bass_drum/orchestral', -2, -3, 0, cut=[0, .6], fade_out=.4), S('pad/strings', -5, -2, 0, cut=[0, 2.0], fade_in=.6, fade_out=.9), S('rise/breath', -3, -3, cut=[0, 1.5], ends=.95), S('step/leaves', -1, -8, .1, scatter=dict(rate=10, dur=1.2, pitch=5, gain=8))],
      lufs=-10.5, seconds=2.2, space='cathedral')
sound(G + 'grow', [
    S('note/harp', 0, 0, 0, cut=[0, 1.0], fade_out=.8), S('heart/beat', -1, 0, 0, **LUB), S('step/leaves', 1, -8, .02), S('note/singing_bowl', 0, -10, 0, cut=[0, .9], fade_out=.7)],
      lufs=-12, seconds=1.1, space='hall')
sound(G + 'reborn', [
    *chord('note/harp', (-5, 0, 4, 7, 12), -3, 0, .06, cut=[0, 2.2], fade_out=1.6), S('magic/cast', -7, -3, 0), S('bass_drum/orchestral', -1, -1, 0, cut=[0, 1.2], fade_out=.9), S('pad/strings', 0, -4, 0, cut=[0, 2.2], fade_in=.05, fade_out=1.6), S('wings/flap', -11, -5, .05, cut=[0, .4], fade_out=.2)],
      lufs=-8.5, seconds=3.0, space='cathedral')
# the great feather: it falls for 1.8 s and stands in the ground
sound(G + 'plunge', [
    S('rise/breath', -4, -3, cut=[0, 1.5], ends=1.8), S('wind/window', 5, -5, 0, cut=[1.1, 3.4], fade_in=.6, ends=1.8), S('whoosh_big/cape', -5, 0, 1.25), S('explosion/near', -7, 2, 1.8), S('bass_drum/orchestral', -5, 1, 1.8, cut=[0, 1.6], fade_out=1.2), S('arrow/hit', -9, 0, 1.8), S('break/rock', -7, -2, 1.8), *chord('note/harp', (-12, -5, 0), -6, 1.8, .03, cut=[0, 2], fade_out=1.6), sub(90, 34, .8, 0, 1.8)],
      lufs=-7.5, seconds=4.0, space='hall')
# a choir of strings, and two beats of the heart that wakes at 4.0 and 4.45 s
sound(G + 'rise', [
    S('pad/strings', -12, -2, 0, fade_in=2.5, fade_out=1.5), S('pad/strings', -5, -4, 1.0, fade_in=1.8, fade_out=1), S('pad/strings', 0, -5, 2.0, fade_in=1.5, fade_out=.8), S('crowd/cheer', -12, -9, .5, cut=[.2, 1.9], fade_in=1.6, fade_out=1, lowpass=2000), S('step/leaves', -3, -8, .4, scatter=dict(rate=4, rate_to=14, dur=3.4, pitch=5, gain=8)), S('floor/creak', -8, -6, 1.2, cut=[.4, .9], events=dict(count=3, gap=.8)),
    S('rise/breath', -2, -1, cut=[0, 1.5], ends=4.0), S('heart/beat', -5, 3, 4.0, events=dict(count=2, gap=.45), **LUB), S('bass_drum/orchestral', -3, 1, 4.0, cut=[0, 1], fade_out=.6, events=dict(count=2, gap=.45)), *chord('note/harp', (-5, 4, 12), -6, 4.45, .08, cut=[0, 1.6], fade_out=1.2)],
      lufs=-8.5, seconds=6.1, space='cathedral')
sound(G + 'seed', *[[
    S('cork/bottle', -4, 0, 0), S('whoosh_fast/tight', -2, -1, 0), S('note/harp', 4 + 3 * s, -7, 0, cut=[0, .8], fade_out=.6), S('leather/grab', 2, -4, 0)] for s in (0, 1)],
    lufs=-11.5, seconds=1.0)
sound(G + 'snap', *[[
    S('whip/crack', -2 - s, 0, 0, cut=[.18, .9], fade_out=.3), S('twigs/snap', -6, -1, 0, cut=[0, .4]), S('note/harp', -7 + s, -4, 0, cut=[0, 1.6], fade_out=1.3, bend=[[0, 0], [.5, -5]]), S('cloth/tear', -3, -4, 0, cut=[.35, .9], fade_out=.2), S('explosion/near', -3, -4, 0)] for s in (0, 1)],
    lufs=-9, seconds=1.8, space='hall')
sound(G + 'soul', [
    S('sigh/person', -6, 0, .1, fade_out=.5), S('gasp/breath', -8, -2, 0, reverse=True), S('wolf/howl', -3, -5, .1, cut=[.6, 1.9], fade_in=.4, fade_out=.8, lowpass=3000), S('note/wine_glass', -8, -11, 0, cut=[0, 1.6], fade_out=1.2), S('wind/window', 4, -7, 0, cut=[1.1, 3.4], fade_in=.4, fade_out=1)],
      lufs=-11, seconds=2.5, space='cathedral')
sound(G + 'stagger', [
    S('heart/beat', -5, 0, 0, events=dict(count=4, gap=.5, softer=-2, loose=.4), **LUB), S('scream/person', -7, -4, .05, cut=[.2, 1.3], fade_out=.8, lowpass=3200), *chord('note/harp', (0, -1, -6), -5, 0, .1, cut=[0, 1.8], fade_out=1.4), S('explosion/near', -5, -3, 0), S('twigs/snap', -5, -5, .1)],
      lufs=-9, seconds=2.7, space='hall')
sound(G + 'strike', *[[
    S('arrow/hit', -3, -1, 0, seed=s), S('twigs/snap', -5, -2, 0, seed=s, cut=[0, .4]), S('punch/body', -4, 0, 0, seed=s), S('break/rock', -4, -5, 0, seed=s), S('note/harp', -5 + 5 * s, -10, 0, cut=[0, .8], fade_out=.6), sub(110, 42, .4, -5, 0)] for s in (0, 1)],
    lufs=-10, seconds=1.2)
sound(G + 'summon', [
    S('bass_drum/orchestral', 0, -1, 0, cut=[0, 1], fade_out=.7), S('explosion/small', -6, -3, 0),     S('pad/strings', -3, -3, 0, fade_in=.6, fade_out=1), S('gasp/breath', -7, -2, .1, events=dict(count=4, gap=.45, loose=.4)), *chord('note/harp', (-8, -1, 4, 8, 11), -6, .2, .16, cut=[0, 1.6], fade_out=1.2), S('break/rock', -8, -4, .2, events=dict(count=3, gap=.4)), S('wolf/howl', -8, -7, .4, cut=[.5, 1.6], fade_in=.4, fade_out=.8, lowpass=2600)],
      lufs=-9.5, seconds=2.8, space='cathedral')
sound(G + 'sweep', [
    S('whoosh/heavy', -2, 0, 0, cut=[.1, .7]), S('wings/flap', -13, 0, .05, cut=[0, .4], fade_out=.2), S('cloth/flag', -7, -2, 0, cut=[.1, .7], fade_out=.2), S('whoosh_big/cape', 0, -1, .1), S('step/leaves', -1, -9, .2, scatter=dict(rate=12, dur=.9, pitch=4, gain=8))],
      lufs=-10, seconds=1.5)
sound(G + 'thread', *[[
    S('whoosh_fast/whip', 0 - s, 0, 0), S('note/harp', 12 - 5 * s, -5, 0, cut=[0, 1], fade_out=.8, bend=[[0, -5], [.2, 0]]), S('bow/shot', -4, -2, 0), S('whoosh/rope', 3, -5, 0, cut=[0, .5])] for s in (0, 1)],
    lufs=-11, seconds=1.2)
sound(G + 'tie', [
    S('leather/grab', -7, 0, 0, events=dict(count=4, gap=.25)), S('floor/creak', -6, -3, .1, cut=[.4, 1.0]), S('heart/beat', -4, 0, .6, events=dict(count=3, gap=.7), **LUB), S('pad/strings', -7, -5, .1, cut=[0, 2.0], fade_in=.4, fade_out=1), S('note/harp', -5, -5, .1, cut=[0, 2.4], fade_out=1.8), S('whip/crack', -6, -3, 0, cut=[.18, .7], fade_out=.2)],
      lufs=-9.5, seconds=3.0, space='hall')
# the heart misses, stops at 2.15 s; then all of it grows from 2.4 s, and flowers at 6.1 s
sound(G + 'dying', [
    S('heart/beat', -5, 2, 0, cut=[0, .34]), S('heart/beat', -6, 1, .6, cut=[0, .34]), S('heart/beat', -7, 0, 1.4, cut=[0, .34]), S('bass_drum/orchestral', -5, 1, 2.15, cut=[0, 1.2], fade_out=1), S('scream/person', -9, -6, .05, cut=[.2, 1.4], fade_out=1.2, lowpass=2800),
    S('step/leaves', -2, -5, 2.5, scatter=dict(rate=4, rate_to=20, dur=3.6, pitch=6, gain=8)), S('floor/creak', -8, -5, 2.8, cut=[.4, .9], events=dict(count=4, gap=.8)), S('pad/strings', -5, -3, 2.5, cut=[0, 2.4], fade_in=3, fade_out=.1), S('rise/breath', -2, -2, cut=[0, 1.5], ends=6.1),
    S('explosion/near', -6, 0, 6.1), S('pad/strings', -5, -1, 6.1, fade_in=.02, fade_out=1.8), S('note/dulcimer', 3, -3, 6.1, cut=[0, 1.4], events=dict(count=6, gap=.14), fade_out=1)],
      lufs=-7.5, seconds=9.6, space='cathedral')

sound(M + 'idle',
      [S('sigh/person', -7, 0, 0, fade_out=.4), S('heart/beat', -4, -3, .4, events=dict(count=2, gap=1.0), **LUB), S('pad/strings', -5, -12, 0, fade_in=.6, fade_out=1)],
      [S('gasp/breath', -7, -1, 0, reverse=True), S('sigh/person', -10, 0, .6, fade_out=.6), S('heart/beat', -4, -4, .2, events=dict(count=3, gap=.9), **LUB), S('note/harp', -12, -12, .3, cut=[0, 1.4], fade_out=1.2)],
      lufs=-12.5, seconds=3.0, space='cathedral')
sound(M + 'hit', *[[
    S('punch/body', -3, 0, 0, seed=s), S('scream/person', -3 - s, -4, .02, cut=[.2 + .2 * s, .5 + .2 * s], fade_in=.02, fade_out=.2, lowpass=3600), S('twigs/snap', -4, -4, 0, seed=s % 2, cut=[0, .3]), S('heart/beat', -1, -4, .15, **LUB)] for s in (1, 2, 3)],
    lufs=-11, seconds=.95)
sound(M + 'death', [
    S('scream/person', -8, 0, 0, glide=-13, lowpass=3400), S('sigh/person', -8, -3, 1.0, fade_out=.8), S('heart/beat', -5, 0, .1, events=dict(count=3, gap=.7, softer=-3), **LUB), S('note/harp', -5, -4, .05, cut=[0, 2.4], fade_out=2, bend=[[0, 0], [2, -7]]), S('step/leaves', -3, -7, .4, scatter=dict(rate=8, dur=1.6, pitch=5, gain=8))],
      lufs=-8.5, seconds=3.0, space='cathedral')
sound(M + 'heal', [
    *chord('note/harp', (-8, -5, 0, 4, 7, 12), -5, 0, .13, cut=[0, 2], fade_out=1.6), S('magic/cast', -7, 0, 0, fade_out=.4), S('pad/strings', 0, -6, 0, fade_in=.4, fade_out=1), S('heart/beat', -2, -2, .3, events=dict(count=3, gap=.6), **LUB), S('sigh/person', -4, -5, .2, fade_out=.4)],
      lufs=-10, seconds=3.2, space='cathedral')
# the Playground plays it too
sound(M + 'summon', [
    S('pad/strings', -12, -2, 0, fade_in=2, fade_out=1.5), S('pad/strings', -5, -4, 1.6, fade_in=1, fade_out=1.4), S('pad/strings', 0, -5, 3.4, fade_in=1, fade_out=1.6), S('crowd/cheer', -12, -9, .5, cut=[.2, 3.2], fade_in=2, fade_out=2, lowpass=2200), S('gasp/breath', -8, -3, .5, events=dict(count=8, gap=.7, loose=.5)), S('heart/beat', -4, 0, .8, events=dict(count=7, gap=.8, softer=.4), **LUB), S('break/rock', -9, -4, 1, events=dict(count=5, gap=.9, loose=.4)), *chord('note/harp', (-5, 0, 7, 12), -6, 5.6, .15, cut=[0, 2.0], fade_out=1.6)],
      lufs=-10, seconds=8.0, space='cathedral')

main()
