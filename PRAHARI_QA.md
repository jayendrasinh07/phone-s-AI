# PRAHARI reply-safety QA

This branch deliberately fails closed. SMS and WhatsApp auto-replies need an allowlisted package, a fresh one-to-one Android MessagingStyle notification, a trustworthy international `tel:` sender URI, and an exact, unique trusted-contact number with the matching channel toggled on. India local numbers in the saved list normalize to +91. An app/device that supplies only a display name or opaque sender key will not auto-reply. The SMS and WhatsApp rules must be checked on real devices using consented test accounts before releasing.

The notification pipeline drops sensitive inputs before Room, the notification flow, logs and AI. It does not purge previously stored records. It persists a short-lived fingerprint before processing a reply to avoid multiple sends after notification updates/restarts. It intentionally does not retry unclear delivery. Only a trusted contact with explicit location consent can request one live location fix; the message is composed locally, not in the cloud. Incoming chat replies do not dispatch remote phone-control actions or read the general NOVA memory vault.

Build a side-by-side debug APK (application ID `com.aistudio.prahari.kpwzqd.qa`) using JDK 17+ and Android SDK 36.1:

```sh
gradle :app:testDebugUnitTest --tests com.example.service.PrahariReplySafetyTest :app:assembleDebug
```

The debug variant uses the normal Android debug key. Do not install over production. A build without local API credentials can test routing/privacy but cannot generate cloud chat replies. Never commit API credentials. Keep live SMS/WhatsApp testing off until each test contact has explicitly opted in.
