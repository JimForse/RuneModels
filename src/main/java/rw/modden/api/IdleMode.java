package rw.modden.api;

/**
 * When the idle animations play.
 * TIMER: after 10 seconds without any action, one random idle animation, once; then the count starts again.
 * LOOP: as soon as the entity stands still, the way the animation file says (a looped animation never stops)
 */
public enum IdleMode { TIMER, LOOP }
