# SeaConditions

A single-file, responsive 7-day Surf & Snorkel Lookahead dashboard for **North County San Diego (Encinitas)** and **La Jolla**.

## Features
- **Zero-Key Live Data** from [Open-Meteo Marine](https://open-meteo.com/en/docs/marine-api) & [Open-Meteo Weather Forecast](https://open-meteo.com/en/docs) APIs:
  - **Encinitas Surf** (`33.0462, -117.2922`): `swell_wave_height`, `swell_wave_period`, `wave_height`, `sea_level_height_msl`, `wind_speed_10m`
  - **La Jolla Snorkel** (`32.8505, -117.2727`): `swell_wave_height`, `wave_height`, `sea_level_height_msl`, `wind_speed_10m`, and rolling 48-hour `precipitation` (runoff check)
- **Schedule & Daylight Filtering**:
  - Evaluates daylight hours (`6:00 AM – 7:00 PM`)
  - Blocks Mon–Fri work hours (`8:00 AM – 2:00 PM` by default, adjustable in real time)
  - Keeps all daylight hours open on weekends
- **Best Upcoming Windows**: Ranks the top 3 Surf and top 3 Snorkel sessions over the next 7 days, highlighting Days 3–7 for planning ahead.
- **Interactive Controls**: Real-time sliders for wave/swell/wind thresholds and work hours (persisted in `localStorage`).

## Quick Start
Open `index.html` directly in any browser, or serve locally:

```bash
python3 -m http.server 8080
```

## Deploy to GitHub & GitHub Pages
```bash
git remote add origin https://github.com/<your-username>/SeaConditions.git
git branch -M main
git push -u origin main
```
Then enable **Settings → Pages → Deploy from branch (`main` / `/ (root)`)** to access it on your phone from anywhere.

## Expanding to Phone Alerts (SMS / Push / Email)
Because Open-Meteo requires no API key, you can automate daily alerts with a lightweight **GitHub Actions** cron workflow (`.github/workflows/daily-alert.yml`) running a small Node/Python script at 6:00 AM PT:
1. **Free Instant Phone Push (`ntfy.sh`)**: `POST` the top "GO" windows to `https://ntfy.sh/<your-private-topic>` and install the ntfy iOS/Android app.
2. **SMS (`Twilio`)**: Send a text message whenever a **GO** window appears in the next 3–7 days.
3. **Email (`Resend` / `SendGrid`)**: Send a formatted morning digest with the 7-day lookahead.
