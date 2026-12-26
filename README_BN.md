# SOHEL VAI VIP Browser — Starter Project

এটি Android Studio Kotlin + WebView Browser starter এবং Node.js backend demo।

## যা আছে
- URL/Search bar, HTTPS navigation
- Back, Forward, Refresh, Home
- Loading progress
- নির্দিষ্ট domain allowlist
- অনুমোদিত domain-এ backend bootstrap request
- JavaScript ও DOM storage
- Mixed content এবং local file access বন্ধ

## গুরুত্বপূর্ণ: এটি এখনো আপনার পুরোনো ৬,৫০৮ লাইনের প্যানেল নয়
আপনার আগের Tampermonkey `.js` ফাইলটি এই অনুরোধের সঙ্গে সংযুক্ত ছিল না। তাই এখানে শুধু পরীক্ষামূলক launcher দেওয়া হয়েছে। আপনার আসল panel integrate করতে সেই সম্পূর্ণ script প্রয়োজন।

কোনো JavaScript যদি ফোনে পাঠানো হয়, ব্যবহারকারী সেটি inspect করতে পারে। তাই prediction-এর গোপন algorithm, VIP passcode verification, subscription check এবং API secret server-এ রাখতে হবে। UI/DOM interaction client-এ থাকলে তা পুরোপুরি hide করা যায় না।

## Android Studio
1. Android Studio-তে এই project folder Open করুন।
2. Gradle Sync শেষ করুন।
3. `MainActivity.kt`-এর `panelBootstrapUrl`-এ আপনার HTTPS backend URL দিন।
4. Run অথবা Build > Build APK(s) করুন।

## Backend
1. Node.js 20+ ইনস্টল করুন।
2. `server` ফোল্ডারে terminal খুলুন।
3. `npm install`
4. `npm start`
5. HTTPS hosting-এ deploy করুন।
6. Android app-এ একই backend URL বসান।

## পরের ধাপের জন্য দরকার
- সম্পূর্ণ Tampermonkey `.js` / `.user.js` ফাইল
- VIP user login ও subscription rules
- আপনার backend domain/hosting
- আপনি integrate করার অনুমতি পাওয়া exact domains

কিছু সাইট WebView বা script injection সীমিত করতে পারে; সে ক্ষেত্রে App তা জোর করে bypass করতে পারবে না। তৃতীয় পক্ষের সাইটে integration করার আগে তাদের শর্ত ও অনুমতি যাচাই করুন।
