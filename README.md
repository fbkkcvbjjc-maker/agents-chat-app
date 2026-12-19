# شات الوكلاء (Agents Chat)

تطبيق أندرويد بتحط فيه رسالة واحدة فتتوّزع على كل الوكلاء المفعّلين مرة واحدة، وكل وكيل يرد في بالونة مستقلة باسمه.

- Kotlin + Jetpack Compose + Material 3، Gradle Kotlin DSL
- الواجهة عربية RTL افتراضيًا
- اتصال MCP (Model Context Protocol) عبر JSON-RPC 2.0 على HTTP
- كل إعدادات كل وكيل مستقلة: الرابط، التوكن، الأداة، قالب الـ arguments، تعليمات افتراضية

## شكل التطبيق

1. فوق: اسم التطبيق + شارة الوضع التجريبي + زر مسح المحادثة + زر الإعدادات.
2. تحتها: صف الوكلاء. كل وكيل ظاهر كـ chip:
   - ● وكيل مفعّل، ○ وكيل مقفول
   - ✎ يعني في تعليمات خاصة للرسالة الجاية للي يخصه هو
   - … يعني مستني رد
   اضغط على الـ chip تكتب تعليمات للرسالة الجاية للوكيل ده بس.
3. في الوسط: المحادثة، كل رد في بالونة مستقلة باسم الوكيل، وأي خطأ يظهر في بالونة الوكيل نفسه ومايوقفش باقي الوكلاء.
4. تحت: خانة رسالة واحدة + زر إرسال.

## إضافة وكيل

من الإعدادات ← «إضافة وكيل»:

1. الاسم (مثلًا Pally أو ميوس أو Instinct).
2. رابط خادم MCP بتاعه (endpoint اللي بياخد JSON-RPC POST).
3. التوكن (Bearer) لو الخادم محتاجه.
4. اضغط «جلب الأدوات من الخادم» وهو ينادي `tools/list`، واختار الأداة اللي بعتها فيها الرسالة (`tools/call`). لو الخادم مش راجع أدوات، اكتب اسم الأداة يدويًا.
5. قالب الـ arguments (JSON). الافتراضي: `{"message": "{{message}}"}`.
   - `{{message}}` يتعوّض بنص الرسالة
   - `{{instruction}}` يتعوّض بتعليمات الوكيل ده بس
   - لو القالب مفيهوش `{{instruction}}` والتعليمات موجودة، بتتلزق في آخر الرسالة عشان توصل للوكيل ده ومتوصلش لغيره

التعليمات الخاصة بتتطبق على رسالة واحدة بس، وبعد الإرسال تتمسح. التعليمات الافتراضية بتفضل دايمًا لحد ما تغيرها.

## الوضع التجريبي (Demo)

افتراضيًا الوضع التجريبي شغال: مفيش أي اتصال بالنت، وكل وكيل بيرد برد تجريبي بيوضح الأداة والتعليمات اللي وصلته والطلب اللي هيتبعت. عشان تجرب وانت بتظبط الإعدادات من غير ما تحتاج خادم شغال. اقفله من الإعدادات عشان يبعت فعليًا.

## إزاي تبني

### من GitHub Actions

كل push على `main` (أو تشغيل يدوي من Workflow Dispatch) بيشغّل `.github/workflows/android.yml`، اللي بيجري اختبارات الوحدة، ويبني `assembleDebug`، ويرفع الـAPK كـartifact اسمه `agents-chat-debug-apk`.

### على جهازك

تحتاج JDK 17 و Android SDK (platform 35) و Gradle 8.11.1:

```bash
gradle :app:testDebugUnitTest
gradle :app:assembleDebug
# الـAPK: app/build/outputs/apk/debug/app-debug.apk
```

أو افتح المجلد في Android Studio (Ladybug أو أحدث) واعمل Run.

## الاختبارات

`app/src/test/java/com/agentschat/app/MessageRoutingTest.kt` بيثبت إن:

- الرسالة بتروح لكل وكيل مفعّل مرة واحدة، والوكيل المقفول بيتخطى
- تعليمات وكيل واحد بتروح له هو بس ومش بتظهر في طلب أي وكيل تاني
- التعليمات الافتراضية بتتطبق لو مفيش تعليمات للرسالة
- علامات التنصيص والسطور الجديدة في الرسالة بتفضل JSON صالح

## حدود النسخة الحالية

- MCP فقط بـ Bearer token. مفيش OAuth ولا حسابات.
- مفيش streaming جوّه البالونة: الرد يظهر مرة واحدة بعد ما يخلص.
- `tools/call` بيرجع النص بس من `content`. لو الأداة رجّعت صور أو غير نص، الرسالة هتظهر نصها JSON خام.
- التوكنز بتتحفظ على الجهاز في SharedPreferences عادية (مش مشفرة) ومابتتكتبش في اللوج. ماتشاركش نسخة الـAPK مع حد.
- المحادثة محفوظة محليًا لحد 500 رسالة، ومفيش مزامنة بين الأجهزة.
- مفيش اختيار موديل ولا أدوات متعددة لكل وكيل: أداة واحدة لكل وكيل.
- لسة محتاج تجربة على جهاز حقيقي مع خادم MCP حقيقي؛ الـCI بيتأكد من البناء والاختبارات بس.

---

# Agents Chat (English)

An Android app that sends one message to several AI agents (Pally, Mews, Instinct, or any MCP server) at the same time and shows each reply in its own bubble.

- Kotlin + Jetpack Compose + Material 3, Gradle Kotlin DSL
- Arabic RTL interface by default
- MCP over JSON-RPC 2.0 on HTTP (plain `application/json` and `text/event-stream` responses)

## How it works

- The top bar has the app name, a demo-mode badge, clear-chat and settings.
- Below it, one chip per agent: `●` enabled, `○` disabled, `✎` has an instruction for the next message, `…` waiting for a reply. Tap a chip to give that one agent its own instruction for the next message.
- The chat area shows one bubble per agent reply or error. A failing agent never stops the others.
- At the bottom, one input and one send button.

## Adding an agent

Settings → Add agent:

1. Name it (Pally, Mews, Instinct, …).
2. Paste its MCP server URL (the JSON-RPC POST endpoint).
3. Paste the bearer token if the server needs one.
4. Tap “Fetch tools from server” to call `tools/list`, then pick the tool that carries the message (`tools/call`). You can type the tool name manually if the server returns none.
5. Set the arguments template. Default: `{"message": "{{message}}"}`.
   - `{{message}}` is replaced with the user's text
   - `{{instruction}}` is replaced with that agent's instruction only
   - if the template has no `{{instruction}}` slot and there is an instruction, it is appended to the message so it still goes to that agent and no one else

Per-message instructions apply to one message and are cleared after sending. Default instructions persist.

## Demo mode

Demo mode is on by default: no network calls, each agent answers with a canned reply that shows the tool, the instruction it received and the request that would be sent. Turn it off in Settings to send for real.

## Building

GitHub Actions runs on every push to `main` and on manual dispatch: unit tests, `assembleDebug`, and the debug APK uploaded as the `agents-chat-debug-apk` artifact.

Locally you need JDK 17, Android SDK platform 35 and Gradle 8.11.1:

```bash
gradle :app:testDebugUnitTest
gradle :app:assembleDebug
```

Or open the project in Android Studio (Ladybug or newer) and run it.

## Tests

`MessageRoutingTest.kt` proves the message reaches every enabled agent once, a disabled agent is skipped, one agent's instruction reaches that agent only, defaults apply when there is no per-message instruction, and quotes/newlines stay valid JSON.

## Limits of this first version

- MCP over HTTP with a bearer token only. No OAuth, no accounts.
- No token streaming inside a bubble: the reply appears once it is complete.
- `tools/call` returns the text parts of `content`; non-text content shows up as raw JSON.
- Tokens are stored in plain SharedPreferences on the device and are never logged. Do not share the APK.
- The conversation is kept locally, capped at 500 messages, with no sync between devices.
- One tool per agent, no model picker.
- Still needs a run on a real device against a real MCP server; CI only proves the build and the unit tests.
