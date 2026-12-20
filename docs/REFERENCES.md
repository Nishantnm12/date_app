# External evidence register

Inspected 2026-12-20. Sources inform proposals; they do not replace the requirements or written legal/vendor approval. No authenticated reference-app session or provider trial was performed.

| Source | Verified use and limit |
|---|---|
| [Sakhi Google Play](https://play.google.com/store/apps/details?id=com.mehphil.sakhi) | Public listing: discovery/Instant Match, languages, listener applications and safety controls. Also advertises video and Teen rating: excluded from our product. No assumptions about internal backend/pricing. |
| [Spring Boot 3.5 requirements](https://docs.spring.io/spring-boot/3.5/system-requirements.html) | Confirms Java 21 falls within supported Java range. Patch/support lifecycle rechecked at foundation approval. |
| [Google Play Payments FAQ](https://support.google.com/googleplay/android-developer/answer/10281818?hl=en) | Describes a potential exception for paid services between two individuals without replay in a Play-distributed app. Our classification is unconfirmed; obtain written review, including credits and all SKUs. |
| [RBI payment aggregator directions](https://rbi.org.in/SCRIPTS/BS_ViewMasDirections.aspx?id=12896) | Relevant regulatory review source; entity/funds flow classification must be determined by counsel and the selected regulated provider. No claim of exemption. |
| [RBI PPI directions index](https://rbi.org.in/Scripts/BS_ViewMasterDirections.aspx) | Review current PPI directions, not an assumption that naming balances coins creates a closed-system exemption. |
| [LiveKit webhook/events](https://docs.livekit.io/intro/basics/rooms-participants-tracks/webhooks-events/) | Documents signed webhook verification, event identifiers, and media-connected meaning of participant_joined. Candidate for managed LiveKit Cloud proof of concept. |
| [LiveKit tokens/grants](https://docs.livekit.io/frontends/reference/tokens-grants/) | Room/participant-scoped grants, source restrictions, Cloud revocation caveats; token expiry alone does not terminate established calls. |
| [LiveKit participant control](https://docs.livekit.io/intro/basics/rooms-participants-tracks/participants/) | Participant permissions/removal candidate for immediate restrictions; validate propagation latency experimentally. |
| [Daily webhooks](https://docs.daily.co/reference/rest-api/webhooks) | Signed callbacks, duplicates, ordering limitations and participant semantic deduplication need explicit handling. |
| [Daily Flutter SDK](https://docs.daily.co/docs/flutter) | Documents mobile audio/video SDK; not proof of our required media/billing evidence semantics. |
| [Agora console](https://docs.agora.io/en/introduction/console-setup) | Project product controls and notification setup exist. Exact human-to-human RTC event and token capabilities remain to be verified; AI event documentation is not interchangeable with RTC. |

Vendor capability assessment (no production selection yet):

| Criterion | LiveKit Cloud | Daily | Agora managed RTC |
|---|---|---|---|
| Trusted media-connected events | Documented media-connected join semantics | Join/leave callbacks documented; prove media semantics | Verify human RTC event semantics in vendor trial |
| Signed callbacks | Documented receiver verification | Documented HMAC/timestamp | Verify current supported validation contract |
| Duplicate/out-of-order recovery | Implement inbox/reconciliation and test | Explicit ordering/semantic dedup caveats | Verify replay/query capabilities |
| Audio-only/2 authorized users | Test restricted grants, no data/video, room limits | Test server settings/tokens and room limits | Test token/channel grants and media restrictions |
| Forced end/revocation/reconnect | Documented controls; prove actual behavior | Prove removal/rejoin behavior | Prove removal/rejoin behavior |
| Flutter/Android reliability | Validate supported SDK and device matrix | Flutter SDK documented; test device matrix | Validate current SDK and device matrix |
| India network/region/privacy/cost | Commercial and field validation pending | Commercial and field validation pending | Commercial and field validation pending |

Recommendation: evaluate LiveKit **Cloud** first because its documented media-connected join event closely fits the billing invariant. Daily and Agora remain alternatives. This is a proof-of-concept ordering, not a final vendor approval or performance claim. Require Java integration support, signed event recovery, Android background/audio-focus tests, network handover, exact participant authorization, recording/transcription disabled at project/room/token levels, documented retention/subprocessors and acceptable India latency/cost before selection. A provider failing trusted two-party evidence cannot support paid launch.

## Supplied SRS evidence

The local SRS v1.0 dated 12 December 2026 was read in full; source path/hash, extracted text and reading limits are recorded in [reconciliation](SRS_RECONCILIATION.md). Its reference list is preserved as source content, not treated as independently revalidated current legal/competitor evidence. No competitor prices, payout cadence or legal commencement date are adopted as a business rule from that list. SRS R2 adult-only competitor wording conflicts with the previously observed Teen listing; our explicit 18+ requirement controls. No fresh browsing was needed to identify requirements and internal document conflicts.
