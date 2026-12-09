# ApnoFix — Hostinger, GitHub APK & Free Firebase Push Guide

**Powered by ANKHIYA LOGISTIC NOKHRA**

---

## 1. Push to GitHub & Build Android APK (1 Click in AI Studio)

1. Click the **GitHub** / **Export** menu at the top of Google AI Studio and select **Push to GitHub** (you do **not** need to share your GitHub password with anyone).
2. Open your new GitHub repository -> click the **Actions** tab.
3. Click **Build ApnoFix Android APK** -> **Run workflow** (or it builds automatically on every push).
4. Once finished, download **`ApnoFix-Debug-APK`** from **Artifacts**, unzip it, and install `app-debug.apk` on your Android phone.

---

## 2. Upload PHP/MySQL Backend to Hostinger hPanel

1. Log in to **Hostinger hPanel** -> **Databases** -> **Management** and create a MySQL Database + User.
2. Open **phpMyAdmin** -> **Import** -> select `hostinger-backend/schema.sql`.
3. Open **File Manager** -> `public_html/` -> create folder `apnofix-api/`.
4. Upload `hostinger-backend/config.php` and `hostinger-backend/api.php` into `public_html/apnofix-api/`.
5. Edit `config.php` and enter your Hostinger Database Name, User, and Password.
6. Test in browser: `https://yourdomain.com/apnofix-api/api.php?action=health`
7. Open the **ApnoFix** app -> **Owner** tab -> **Offer & Hostinger** -> paste `https://yourdomain.com/apnofix-api/` and tap **Save & Test Hostinger Connection**.

---

## 3. Free Background Alerts with Firebase Cloud Messaging (FCM)

ApnoFix already includes `ApnoFixMessagingService` + Hostinger FCM HTTP v1 push support:
1. Go to [Firebase Console](https://console.firebase.google.com/) -> **Create Project** (Free Spark Plan).
2. Add an **Android App** with package name **`com.aistudio.apnofix.nokhra`** -> download `google-services.json` and place it in `app/google-services.json` in your GitHub repo (the next GitHub Actions APK build will automatically include FCM!).
3. In Firebase Console -> **Project Settings -> Service Accounts -> Generate new private key**, download the JSON file and upload it **outside** `public_html` on Hostinger (e.g. `/home/your_user/firebase-service-account.json`, or update `FIREBASE_SERVICE_ACCOUNT_PATH` in `config.php`).
4. Now Admin booking alerts, Customer technician visit alerts, and Technician job dispatch alerts will ring even when the app is completely closed!
5. If upgrading an earlier Hostinger database, run this SQL in phpMyAdmin:
   ```sql
   ALTER TABLE alerts MODIFY target_role ENUM('ADMIN', 'CUSTOMER', 'TECHNICIAN') NOT NULL;
   ALTER TABLE fcm_tokens MODIFY role ENUM('ADMIN', 'CUSTOMER', 'TECHNICIAN') NOT NULL;
   ```

