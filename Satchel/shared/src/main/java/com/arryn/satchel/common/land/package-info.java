/**
 * Building land ahead of players without making the server wait. A module asks with {@code
 * Satchel.requestLand}, holds the {@link com.arryn.satchel.common.land.LandRequest} it gets back, and hears
 * {@link com.arryn.satchel.common.land.LandProgress} as the work moves on. The rest decides how fast to go.
 * It names no server class, so tests can run it.
 */
package com.arryn.satchel.common.land;
