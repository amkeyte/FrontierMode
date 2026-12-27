package com.arryn.frontiermode.core;

/** What adding to or removing from a set did: whether the set changed. */
// see wiki frontiermode/architecture/module-graph § Operation outcomes
public enum SetChange {
    /** The entry was added, or removed. */
    CHANGED,
    /** The set already had the answer: the entry was already there, or was not there to remove. */
    UNCHANGED
}
