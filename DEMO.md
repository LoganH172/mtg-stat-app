# Commander Ledger final demo

**CSCI 4420 · Cayden Marty and Logan Handberry**

Commander Ledger records Magic Commander results across multiple Android devices. One player creates a room, another joins using its code, and each chooses a commander. The host records the winner once. Both players see the same saved match and their own updated statistics.

## Design

```mermaid
flowchart LR
    A["Host Android<br/>Compose and Room"] -->|gRPC and Protobuf| S["Java gRPC server"]
    B["Guest Android<br/>Compose and Room"] -->|gRPC and Protobuf| S
    S -->|Transactions| DB[(MySQL)]
    S -->|HTTPS| C["Scryfall card data and daily prices"]
```

- Each registered player has a UUID and a separate session. Match and stats RPCs validate the session metadata.
- MySQL is the source for shared results. The server checks room membership, selected commanders, and the winner before persisting the result in one transaction. An identical retry returns the saved result.
- Android caches downloaded profiles, match history, card details, and leaderboard standings. The result queue stores the original Protobuf request so retries preserve the winner and optional cards.
- Scryfall returns card metadata and printing-specific daily prices. Android displays the finish, currency, and retrieval time when a price is present.

## Demo sequence

1. Register one account per phone and create a shared room. Show the code on the host and use it to join on the guest.
2. Choose a commander on each phone. Refresh the host room and show the same participants and selections.
3. Record a winner on the host. Include one optional card if time allows. Show the same match in both histories, then show the updated records and shared leaderboard.
4. For the offline demo, open a fresh room and refresh the roster after both commanders are chosen. Pause the server connection, submit on the host, and show the result waiting to sync. Restore the connection and verify one saved match on both devices.

## Verification checklist

| Check | Expected result |
| --- | --- |
| Unauthorized RPC | Missing session is rejected |
| Host and guest choose commanders | One shared room shows both selections |
| Duplicate result requests | Both return the same match and it counts once |
| Optional cards filled or omitted | Selected cards persist or are absent |
| Card price unavailable | The price is shown as unavailable |
| Saved result after reconnect | The original result is submitted and the queue is cleared after confirmation |
| Server restart | Accounts sign back in and still see saved history |
| Shared leaderboard | Both clients get consistent rankings after refresh |

[Setup and commands](README.md)
