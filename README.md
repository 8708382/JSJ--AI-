# JSJ AI V121 — SOVEREIGN INTELLIGENCE PLATFORM
### Theme V21 Sovereign Blue • Live Mission Memory • Executive Brain • Sovereign Security Gate

Welcome to **JSJ AI V121**, an autonomous, sovereign personal AI companion designed for natural conversation, goal-driven mission orchestration, persistent memory continuity, and native Android capability integration.

---

## 🚀 Quick Start Guide

### 1. Prerequisites
- **Node.js**: v18.0.0 or higher (v20+ recommended)
- **npm** or **bun** / **yarn**

### 2. Installation
```bash
# Extract the updated V121 ZIP archive
unzip Updated_JSJ_AI_V121_Source_Code.zip -d jsj-ai-v121
cd jsj-ai-v121

# Install dependencies
npm install
```

### 3. Environment Setup
Create a `.env` file from `.env.example`:
```bash
cp .env.example .env
```
*(Optional)* Add your Gemini API key:
```env
GEMINI_API_KEY=your_gemini_api_key_here
PORT=3000
```

### 4. Running the Development Server
```bash
npm run dev
```
The app will launch at: `http://localhost:3000`

### 5. Running Production Build
```bash
npm run build
npm start
```

---

## 🧪 Verification & Audit Suites

Run all built-in automated test suites:

```bash
# 1. Live Mission Memory (30/30 scenarios)
npx tsx scripts/run-live-mission-memory-audit.ts

# 2. Executive Brain Layer (25/25 scenarios)
npx tsx scripts/run-executive-brain-audit.ts

# 3. Core System Regression Matrix (99/99 automated tests)
npx tsx scripts/run-audit-99.ts

# 4. Sovereign Agent Orchestrator (15/15 scenarios)
npx tsx scripts/run-orchestrator-audit.ts

# 5. Phase 1.1 Hardening & Orb Interaction (30/30 scenarios)
npx tsx scripts/run-hardening-audit-30.ts

# 6. Mission Control & Ambient Conversation (16/16 scenarios)
npx tsx scripts/run-mission-audit.ts
```

---

## 📱 Android Build Instructions

- **Application ID:** `com.jsjai.app`
- **Version Name:** `121.1.0`
- **Version Code:** `121`

The native Android project (Kotlin + Jetpack Compose) is located inside `/android` and uses the Android Gradle Wrapper (`android/gradlew`).

### Debug APK & Unit Tests (Recommended)
```bash
cd android
chmod +x ./gradlew
./gradlew clean :app:testDebugUnitTest :app:assembleDebug --no-daemon
```
Or via the build pipeline script:
```bash
chmod +x build_apk.sh
./build_apk.sh debug
```
Verified output: `android/release/JSJ_AI_V121_debug.apk` (and `JSJ_AI_V121_debug.zip`).

### Production Release Signing
Release builds **never** fall back to debug signing. See [`RELEASE_SIGNING.md`](RELEASE_SIGNING.md) for secure keystore creation and external environment-variable signing instructions (`./build_apk.sh release`).

Or open the `/android` directory directly in **Android Studio** and click **Build > Build Bundle(s) / APK(s) > Build APK(s)**.

---

## 🏛️ Architecture Overview

```
USER
  ↓ (Voice / Orb / Omnibar)
NATURAL CONVERSATION & AMBIENT MODE
  ↓
LIVE MISSION MEMORY (Persistent Continuity & "While You Were Away")
  ↓
EXECUTIVE BRAIN (Decide • Prioritize • Decompose • Next-Best-Action)
  ↓
MISSION CONTROL (Milestone State Machine & Checkpoints)
  ↓
SOVEREIGN AGENT ORCHESTRATOR (14 Specialist Agents)
  ↓
SOVEREIGN SECURITY GATE (Cryptographic One-Time Approval Tokens)
  ↓
TRUTH VERIFICATION ENGINE (Empirical Evidence & Telemetry Corroboration)
  ↓
MEMORY ENGINE (Indexed V3 Memories)
```

---

## 🛡️ Sovereign Security & Kill Switch

- **Zero-Bypass Gating**: High-risk hardware actions (calls, firmware, wipes) require explicit user cryptographic approval tokens.
- **Global Emergency Stop**: Engaging the Kill Switch synchronously halts all voice synthesis, aborts fetch pipelines, revokes unconfirmed tokens, and freezes background tasks.

---

*JSJ AI V121 — Sovereign Intelligence Architecture*
