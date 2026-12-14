# ABMS Web Application

This directory contains the complete **ABMS** Web Application designed to sync bi-directionally with the ABMS Android APK using the shared Firebase project (`gen-lang-client-0195264892`) and Firestore database (`ai-studio-android-abms-318a161d-1d74-4948-9b97-e1023033f3d7`).

## Local Preview / Hosting
1. Serve this folder with any static HTTP server:
   - `npx serve web` or `python3 -m http.server 8080 --directory web`
2. Or deploy directly to Firebase Hosting:
   - `cd web && firebase deploy --only hosting`

## Default Login Credentials
- **Owner**: `ABMS-AHMER-4829` / PIN `4829`
- **Staff**: `EMP-101` / PIN `1111`
