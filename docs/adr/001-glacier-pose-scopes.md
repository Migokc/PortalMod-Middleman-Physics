# Restore Glacier pose scopes after injected returns

## Status

Accepted.

## Context

Glacier enters a player collision context at the start of a pose-fit query and exits at its return hook. PortalMod's return hook can issue an earlier return, bypassing Glacier's cleanup. Subsequent player collision queries scan the accumulating contexts. Ordinary return injections cannot reliably protect every return introduced by other mixins.

## Decision

After mixin injection, wrap the completed pose-fit method with context-depth capture and cleanup on every return and exception. Apply this only when Glacier's pose-entry hook is present. Preserve contexts that existed before the query.

## Consequences

Pose-fit results and valid nested platform scopes remain intact. No Glacier dependency is added. The wrapper depends on the supported pose-method signature and must be verified in a real transformed client, including with Glacier absent. The hidden-client regression also exercises early returns, blocked poses, nested scopes and exceptions.
