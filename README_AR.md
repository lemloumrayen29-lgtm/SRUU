# SRUU — Système de Réponse aux Urgences Urbaines (JADE)

نظام متعدد الوكلاء (JADE 4.6) لمحاكاة الاستجابة للطوارئ في مدينة افتراضية (شبكة 12×12). المشروع جاهز للاستيراد في Eclipse (اسم المشروع `SRUU-Complete`)، والكود متوافق مع Java 8 فما فوق (جُرّب على Java 21).

## 1. التشغيل السريع (Eclipse)
1. `File → Import → Existing Projects into Workspace` ثم اختاري مجلد المشروع.
2. تأكدي أن `lib/jade.jar` في Build Path (موجود في `.classpath`).
3. اضغطي بزر الفأرة الأيمن على أحد ملفات التشغيل الجاهزة → **Run As**:
   - `Scenario_1.launch` — حادثان متزامنان (FIRE + MEDICAL)
   - `Scenario_2.launch` — تعارض موارد: استباق وإلغاء وإعادة تعيين
   - `Scenario_3.launch` — سيناريو كامل + تقرير Logger
4. من خارج Eclipse: `run_scenario1.bat|.sh` و`run_scenario2…` و`run_scenario3…` (تُترجم وتشغّل).

ملفات السجل تُكتب في مجلد `logs/` (جذر المشروع):
`sruu_audit.log` (سجل منظم) و`sruu_audit.csv` و`sruu_report.txt` (التقرير النهائي). يُطبع التقرير أيضاً في الـ Console عند انتهاء كل الحوادث.

> لمراقبة الرسائل في الـ Sniffer: ابدئي المراقبة قبل أول حادث (الحوادث تبدأ بعد 3–4 ثوانٍ)، أو كبّري أرقام التأخير في وسائط الحساسات (مثلاً `FIRE-3-30000`).

## 2. الوكلاء (9 أنواع + المستشفى)
| الوكيل | الدور | DF capability |
|---|---|---|
| SensorAgent | إحداثيات ثابتة؛ يرسل `INFORM(Alert)` | — |
| DispatcherAgent | Contract Net + دالة المنفعة + إعادة التعيين | DISPATCHER |
| AmbulanceAgent | MEDICAL؛ FSM + نقل المريض للمستشفى | MEDICAL |
| FirefighterAgent | خزان ماء + `INFORM ABORT` | FIRE, RESCUE |
| PoliceAgent | دورية عند الخمول + تأمين المحيط | CROWD_CONTROL, PERIMETER |
| BCUAgent | BIOHAZARD و CRYOGENIC_LEAK | BIOHAZARD_CONTAINMENT |
| MedicalCoordinatorAgent | سجل المستشفيات والأسرّة، أقرب مستشفى، تنبيه التشبع | MEDICAL_COORDINATION |
| HospitalAgent | الأسرّة الفعلية، قبول/رفض المرضى | HOSPITAL |
| TrafficControllerAgent | ممرات طوارئ مع مهلة انتهاء | TRAFFIC_CONTROL |
| LoggerAgent | سلبي: ملف سجل + تقرير المقاييس | INCIDENT_LOGGER |

## 3. مطابقة دفتر الشروط
| الشرط | التنفيذ |
|---|---|
| Contract Net رسمي | `ContractNetInitiator/Responder`؛ CFP ← PROPOSE ← ACCEPT/REJECT ← INFORM/FAILURE؛ نزاع واحد لكل «خانة» (slot) |
| أنطولوجيا | `sruu.ontology.EmergencyOntology` (BeanOntology + FIPA-SL): 17 صنفاً (Alert, Offer, Respond, MissionReport, …) |
| دالة المنفعة | `sruu.decision.UtilityFunction`: المسافة، زمن الوصول، تطابق النوع (× الموارد)، الحمل؛ الأوزان تتغير مع الخطورة |
| لا أسماء ثابتة | كل الاكتشاف عبر DF بالاشتراك (`ProviderDirectory`) |
| لا انتظار نشط | لا `Thread.sleep` ولا `while(true)`: Cyclic/Ticker/Waker فقط |
| إحداثيات عبر ACL | الإحداثيات تنتقل فقط داخل `Offer` و`MissionReport`؛ لا متغيرات عامة |
| حركة تدريجية | `TickerBehaviour` واحد لكل وحدة (خطوة لكل tick، خطوتان داخل ممر الطوارئ) |
| إعادة التعيين | استباق وحدة أقل أولوية، تخلي وحدة (ABORT)، فشل القبول، ظهور وحدة أفضل (re-bid بهامش 0.10) |
| منع الجمود | طوابير محدودة بزمن، مهلة انتظار تصريح الشرطة، مهلة انتظار المستشفى، حد أدنى لعمر الالتزام قبل الاستباق |
| Logger | `logs/sruu_audit.log|csv` + `sruu_report.txt` (زمن الاستجابة، غير المحلولة، الإلغاءات…) |

## 4. دالة المنفعة
`U = wD·D + wE·E + wM·M + wL·(1−L)` حيث
D = 1 − المسافة/22، E = 1 − ETA/40 (ticks، مسار BFS)، M = تطابق(النوع) × (0.5 + 0.5·الموارد)، L = الحمل.
مع σ = (الخطورة−1)/4: `wD=0.20, wM=0.30, wE=0.25+0.20σ, wL=0.25−0.20σ` (المجموع = 1).
عرض يستلزم استباق وحدة مشغولة يُضرب في 0.70 ولا يُقبل إلا إذا كانت الخطورة أعلى بدرجتين على الأقل.

## 5. وسائط الوكلاء
- وحدة: `(x, y [, تأخير_دخول_الخدمة_ms])`
- حساس: `(x, y, TYPE-SEVERITY-DELAYms, ...)` مثل `(2,8,FIRE-3-4000)`
- مستشفى: `(name, x, y, beds [, فترة_الخروج_ms])`

## 6. الحدود
محاكاة تعليمية: الخريطة والعوائق ثابتة في `CityMap`؛ الأوزان مختارة يدوياً (غير مضبوطة تجريبياً)؛ لا واجهة رسومية للخريطة (الحالة تظهر في الـ Console والسجل).
