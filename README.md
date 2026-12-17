# GAIGS — Global AI Decentralized Governance System (Android)

Native Kotlin + Jetpack Compose implementation of GAIGS / NewDawn Civic Operating System.

## Core Workspaces & Architecture
- **Auth & Private Preview**: Connects to the GAIGS Cloudflare Worker API (`GAIGS_API_BASE`) or enters on-device Interactive Preview without collecting phone numbers or national IDs.
- **Transparent Action Feed**: Deterministic weighted ranking (`relevance`, `proximity`, `evidence`, `trust`, `freshness`) with Photo Picker attachments (`PickVisualMedia`).
- **Governed Decisions & Constitution**: Standard, constitutional, and emergency rules engines, turnout transparency (`—` when eligible roster is untracked), SHA-256 ballot receipts, and society formation petitions (`GAIGS-CONSTITUTION-1.0.0`).
- **Projects, Marketplace & Simulation Ledger**: Proposal-gated projects with milestone proof hashes and independent verifier checks, skill-ranked work marketplace, and `GCR` simulation wallet ledger.
- **Communities, Society Admin & Spatial Map**: Approximate (~100 m) coarse location sorting (`ACCESS_COARSE_LOCATION` opt-in), private membership reviews with mandatory reasons, audit trails, and spatial radar.
- **Personal JARVIS & Mission Desk**: Android Keystore AES-256-GCM local memory vault, NASA EONET + GDACS live signals, Humanity Lab 5x5 resilience simulation with SHA-256 completion receipts, and full MQ Creator Library (`260+` indexed resources).
