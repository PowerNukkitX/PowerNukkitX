# Networking

PowerTodiumX uses CloudburstMC's Netty NetherNet transport. It provides HTTP join signaling, WebRTC negotiation, ICE, DTLS, SCTP, and the reliable/unreliable data channels. The accepted `NetherNetChildChannel` is the entry point for the Bedrock protocol pipeline.

Bedrock 1.26.70 and 1.26.71 use protocol 2259. The protocol number is independent of the NetherNet transport. The initial packet ingress currently parses only the first VarInt packet ID; full packet codecs and login state machine remain TODO.

The default listener uses TCP signaling and UDP ICE/media on port 19132. Hosts must permit both TCP and UDP and configure public ICE candidates/NAT forwarding where needed.
