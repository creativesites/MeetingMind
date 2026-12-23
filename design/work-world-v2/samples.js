/* Three ordinary people and their long notes. {+3} and {-2} become real dates near today. Sample content only. */
const DEV_PLAN=`# Harbor bookings: planning chat
ChatGPT said:

## Where things stand
The booking flow works end to end on the web and the calendar sync is stable. What is left before patients can use it is reminders, the clinic's sign-off on wording, and a round of testing on the older Android phones that most patients carry. The risk is not the code. It is that the clinic has not yet agreed what a reminder should say, and nobody has been named to agree it.

## Key facts
- Launch date: {+12}
- Reminder channel: SMS
- Reminder timing: 2 hours before
- Monthly SMS budget: $40

## Why SMS and not email
Most patients at this clinic book from a phone and many do not check email during the week. An email reminder is cheaper, but a reminder that is not read does not reduce no-shows, which is the whole reason the clinic asked for the feature. SMS costs a little for every message, so the message should be short enough to fit in one segment: under 160 characters, with no accented letters that would push it into a second segment.

A good first wording is: "Harbor Clinic: you have an appointment tomorrow at 10:30. Reply NO to cancel." It says who is writing, when, and what to do. It does not mention the reason for the visit, because a phone is often shared in a family.

## Phase 1: reminders
- [x] Booking form
- [x] Calendar sync
- [ ] Sam: set up the SMS provider (by {+4})
- [ ] Send Maya the SMS wording (by {-2})

## Phase 2: testing with real people
- [ ] Test booking on an old Android phone (by {+2})
- [ ] Maya: confirm the clinic's opening hours (by {-1})
- [ ] Run five bookings with reception watching (by {+8})

## Phase 3: launch week
- [ ] Put a printed sign at reception with the booking link (by {+11})
- [ ] Watch the no-show rate for two weeks

## Costs
| Item | Monthly |
|---|---|
| SMS messages | 28 |
| Hosting | 12 |
| Domain | 1 |

## Decisions
- We agreed reminders go by SMS, not email.
- Patients can book without creating an account.

## Risks
- Wording is not signed off, and no one is named to sign it.
- A provider may take several days to approve a sender name.

## Patient journey
1. Patient books on the web
2. A reminder goes out by SMS
3. Patient replies NO to cancel
4. Reception sees the free slot
5. The slot is offered again

## Built with
- Next.js, TypeScript, Postgres, Clerk

## Later ideas
- Offer a cancelled slot to the waiting list automatically
- Reminders in the patient's own language

## Ask Maya
- Who can sign off the wording if you are away?

## Open questions
- Who approves the reminder wording?
- Should a cancelled slot be offered to the waiting list automatically?`;
const DEV_ARCH=`# Reminder service: how to build it
Claude said:

## Short version
Keep it boring. A scheduled job every five minutes finds appointments that need a reminder, sends each one once, and records that it was sent. Do not send from the booking request itself.

## Why not send at booking time
If the reminder is queued inside the request that creates the booking, a slow provider makes the patient wait, and a failed send can lose the booking or the reminder. A separate job can retry safely, and you can see in one table what was sent and what was not.

## The one rule that matters
Sending must be safe to repeat. Give every reminder a key made of the appointment and the reminder type, and make that key unique in the database. Insert the row first, then send. If the job runs twice, the second insert fails and nothing is sent again.

\`\`\`sql
create table reminders (
  appointment_id uuid not null,
  kind text not null,
  sent_at timestamptz,
  primary key (appointment_id, kind)
);
\`\`\`

## Time zones
Store appointment times in UTC and keep the clinic's time zone beside them. Work out "tomorrow" in the clinic's zone, not the server's. Most reminder bugs come from this.

## Key facts
- Reminder timing: 24 hours before
- Retry limit: 3 attempts

## What to do next
- [ ] Fix the time zone handling in the scheduler (by {+1})
- [ ] Add a unique key on appointment and reminder type (by {+3})
- [ ] Log every failed send with the provider's reason

## Open questions
- What should happen if a patient has no mobile number?`;
const DEV_VOICE=`# Voice note after the clinic visit
Spoken on the walk back.

Okay, so I just left the clinic. Maya was happy with the booking page, she actually booked a fake appointment on her own phone while I was standing there, which was the best part. The thing she keeps coming back to is cancellations. Reception spends a lot of the morning on the phone with people who want to move a slot, and if patients can reply to the message that would save them real time.

I told her I would send the wording this week and I haven't yet, so that is on me.

She also said the clinic closes early on the last Friday of the month, which the calendar does not know about.

We decided reply to cancel goes in the first version, but moving a slot does not.

Things I need to do: I need to add the early closing day to the calendar. I need to write back to Maya about what replying NO will do.

Can the provider receive replies on the sender name, or do we need a number?`;
const DEV_RAISE=`# Pre-seed: notes for the next call
Gemini said:

## Summary
Six investors contacted and two second meetings. The strongest signal so far is from Fern Capital, who care more about how often clinics come back than about revenue today. The numbers page is out of date and is the next thing to fix.

## Key facts
- Round size: $350k
- Runway: 9 months
- Second meetings: 2

## What Fern will ask
They asked about retention after the second month, what it costs to serve one clinic, and who else is in the round. Answer the first with a small honest table, even if the numbers are early. An investor can work with a small number. They cannot work with a vague one.

## Use of funds
| Area | Amount |
|---|---|
| Two engineers, one year | 220000 |
| Clinic onboarding | 70000 |
| Buffer | 60000 |

## Next steps
- [ ] Update the numbers page for Priya (by {+1})
- [ ] Write the one-page memo (by {+6})
- [ ] Priya: intro to Fern's platform partner (by {+5})

## Open questions
- Do we show 9 or 12 months of runway?`;
const DEV_APP=`# Mobile app v2: onboarding
Claude said:

## Where things stand
Design is finished. The build is about half way: the new first screen and the sample data are in, sign-in is not.

## Decisions
- We decided people can try the app without an account.
- The account is asked for only when there is something worth saving.

## What to do next
- [ ] Wire up the new sign-in screen (by {+1})
- [ ] Tom: draw the empty states (by {-3})
- [x] Onboarding design
- [x] Crash reporting`;

const AC_EMAIL=`# Email thread: year end for Mwale Hardware
From Joseph Mwale, forwarded with my replies.

## Where things stand
Joseph has sent bank statements up to November. December's statement, the stock count and the loan letter are still missing. Without the stock count the accounts cannot be closed, and the filing deadline does not move because of it.

## Key facts
- Filing deadline: {+20}
- Turnover: 1,240,000
- Stock count date: {+5}

## What Joseph said
He plans to count stock himself with two staff. Last year the count was done on paper and two pages went missing, so this year ask for photos of each sheet on the day it is filled in. He also mentioned that they bought a second delivery truck in August, paid partly by a loan and partly in cash from the till. The cash part is not in the bank statements and will need a signed note and the seller's receipt.

## How the year end works
1. Collect statements and the stock count
2. Reconcile the bank
3. Draft the accounts
4. Joseph signs
5. File the return

## Ask Joseph
- Who will sign if you are travelling in filing week?

## Documents
- [x] Bank statements January to November
- [ ] Joseph: send December bank statement (by {+4})
- [ ] Joseph: send the signed stock count (by {+7})
- [ ] Joseph: send the loan letter for the delivery truck (by {-2})
- [ ] Ask for the receipt for the cash part of the truck (by {+1})

## Open questions
- Was the truck bought in the business name or in Joseph's name?`;
const AC_AI=`# VAT and the delivery truck
Gemini said:

## Short version
Treat the truck as an asset bought in the year, not as an expense. Whether any VAT on it can be claimed depends on the invoice and on how the vehicle is used, so check both before putting a figure in the return. Confirm the current rules with the revenue authority before filing.

## What to collect
You need a proper tax invoice in the business name, the loan agreement, proof of the cash paid, and a short note on what the truck is used for. If it is also used privately, the claim may have to be split.

## Depreciation
| Asset | Cost |
|---|---|
| Delivery truck | 185000 |
| Shelving | 22000 |
| Till computer | 9500 |

## Risks
- A cash payment with no receipt may not be accepted.
- A late stock count pushes the work into the filing week.

## What to do next
- [ ] Check the truck invoice shows the business name (by {+3})
- [ ] Draft the depreciation schedule (by {+9})`;
const AC_VOICE=`# Voice note: call with Grace
Spoken after the phone call.

Grace from the salon called about payroll. She has taken on a second stylist and wants to know what she pays on top of the wage. I said I would send a one page explanation with a worked example.

Key things: Payroll date: {+6}

She also wants to stop keeping receipts in a shoebox. We agreed she will photograph them every Friday.

I need to send Grace the payroll example. I need to set up the Friday reminder for her.

Does the new stylist count as an employee or is she renting the chair?`;
const AC_NGO=`# Youth trust: quarterly report
Claude said:

## Where things stand
The donor report is due soon. The spending table reconciles except for transport, where three trips have no signed forms.

## Key facts
- Report due: {+10}
- Budget used: 72%

## What to do next
- [ ] Chase the three transport forms (by {+2})
- [ ] Lena: approve the narrative section (by {+8})
- [x] Reconcile the main account`;

const SH_PLAN=`# Opening a second bread stall
ChatGPT said:

## Where things stand
The first stall sells out by ten most mornings. A second stall near the bus station could work if the baking fits into the hours you already start at. The oven, not the money, is the limit: one oven load is about thirty loaves and takes forty minutes.

## Key facts
- Opening date: {+25}
- Loaf price: 28
- Loaves per day: 90

## Can the oven keep up
At thirty loaves a load you need three loads for the first stall and two more for the second. That is a start about ninety minutes earlier, or a second hand in the kitchen. Before paying a deposit for the stall, run one week at the higher volume and see what breaks. It is much cheaper to find out in your own kitchen than after you have promised a landlord.

## How a selling morning works
1. Start the oven at four
2. Three loads for the first stall
3. Two more for the second
4. Stalls open at six

## Ideas for later
- Sell rolls to the school canteen

## Week 1: test the kitchen
- [ ] Bake five loads on three mornings (by {+4})
- [ ] Write down what runs out first

## Week 2: the stall
- [ ] Visit the bus station at 7 in the morning and count people (by {+6})
- [ ] Ask the council about the permit (by {-1})

## Week 3: get ready
- [ ] Buy a second table and a cash box (by {+18})
- [ ] Chipo: agree her hours (by {+12})

## Costs
| Item | Amount |
|---|---|
| Stall deposit | 1500 |
| Table and cover | 900 |
| Permit | 350 |
| Extra flour, first week | 1100 |

## Risks
- A power cut stops the morning bake.
- Unsold bread at the new stall in the first weeks.

## Open questions
- What happens to loaves that do not sell by noon?`;
const SH_SUPPLIER=`# Flour supplier: what Mr Banda offered
Notes I typed after the visit.

## Summary
Mr Banda can deliver twice a week and gives a better price from ten bags. He wants payment on delivery for the first month.

## Key facts
- Flour bag price: 610
- Delivery days: Monday and Thursday
- Loaf price: 30

## What he said
If the order is in by Saturday noon it comes on Monday. He will not hold a price for longer than a month, because the mill changes it. He suggested storing the bags on a pallet, off the floor, since the last rains spoiled two bags at another customer.

## To do
- [ ] Order ten bags for the test week (by {+2})
- [ ] Get a pallet for the store room (by {+3})`;
const SH_ORDERS=`# Wedding cake order
From messages with Mrs Tembo.

## Key facts
- Collection date: {+9}
- Deposit paid: 400
- Balance: 800

## What she wants
Three tiers, vanilla and lemon, white icing with fresh flowers that she will bring herself. No nuts anywhere, her nephew is allergic, so the tins and the bench must be washed before starting.

## To do
- [ ] Buy the cake boards (by {+4})
- [ ] Confirm the flowers arrive before 8 (by {+8})
- [ ] Mrs Tembo: pay the balance (by {+9})`;
const SH_HOME=`# Kitchen repairs
## Summary
The oven door seal is torn and loses heat.

## To do
- [ ] Ask Daniel to replace the oven seal (by {+3})
- [x] Clean the flour store`;

const MTG=(id,title,project,day,time,who,state,talk)=>({id,title,project,day,time,who,state,talk});
const S_=(id,project,title,from,ago_,text)=>({id,project,title,from,ago:ago_,text});
const PR=(id,name,short,color,goal,dial,due)=>({id,name,short,color,goal,dial,due,locked:false});
const H=(id,name,role,dress,hat)=>({id,name,role,dress,hat});
const DEV_LATER=`# After the clinic call
Claude said:

## Where things stand
The wording is agreed and the provider is set up. What is left is testing on old phones, so the launch moves a few days to give that room.

## Key facts
- Launch date: {+16}

## Done
- [x] Send Maya the SMS wording
- [x] Sam: set up the SMS provider

## Answered
- Who approves the reminder wording? — Maya approves it herself

## What to do next
- [ ] Test reply NO on two real phones (by {+4})

## Later ideas
- A weekly no-show report for the clinic`;
const AC_LATER=`# Joseph dropped by
## Where things stand
The loan letter arrived and the truck is confirmed in the business name. Only the stock count is holding the accounts.

## Key facts
- Stock count date: {+8}

## Done
- [x] Joseph: send the loan letter for the delivery truck

## Answered
- Was the truck bought in the business name or in Joseph's name? — In the business name

## What to do next
- [ ] Check the signature on the loan letter (by {+2})`;
const SH_LATER=`# After a test week
## Where things stand
The oven kept up with five loads once Chipo started earlier. The permit is the only thing that could still stop the stall.

## Key facts
- Loaf price: 30
- Loaves per day: 140

## Done
- [x] Bake five loads on three mornings
- [x] Ask the council about the permit

## Answered
- What happens to loaves that do not sell by noon? — Sell them to the school at half price

## What to do next
- [ ] Pay for the permit (by {+3})`;
const WHO={
  dev:{later:DEV_LATER,label:'A developer building a product',line:'Projects, AI planning chats, clinic visits',word:'Projects',
    projects:[PR('harbor','Harbor Clinic bookings','HARBOR','#e0655f','Patients book online and stop missing visits.','propose',12),PR('raise','Pre-seed raise','RAISE','#8a66cc','Close the round before the runway gets short.','watch',48),PR('app','Mobile app v2','APP V2','#3f9a52','Ship the new onboarding.','safe',21)],
    people:[H('maya','Maya Okafor','Clinic manager','#2f8f6b',null),H('sam','Sam Lee','Developer','#f2a33a','#e0655f'),H('priya','Priya Nair','Investor, Fern Capital','#8a66cc',null),H('tom','Tom Reyes','Designer','#4f8fd8','#d9b46a')],
    sources:[S_('s1','harbor','Harbor bookings: planning chat','ChatGPT',6,DEV_PLAN),S_('s2','harbor','Reminder service: how to build it','Claude',3,DEV_ARCH),S_('s3','harbor','Voice note after the clinic visit','You, spoken',1,DEV_VOICE),S_('s4','raise','Pre-seed: notes for the next call','Gemini',2,DEV_RAISE),S_('s5','app','Mobile app v2: onboarding','Claude',5,DEV_APP)],
    meetings:[MTG('m1','Harbor sync','harbor',0,'10:30',['maya','sam'],'next',`# Harbor sync\nTranscript of the meeting.\n\n## What was said\nMaya said reception would prefer reminders the day before. Sam said the provider approves a sender name in about three days. Maya asked what a message costs and whether patients can confirm by reply.\n\n## Key facts\n- Reminder timing: 24 hours before\n- Sender approval: 3 days\n\n## Decisions\n- We agreed patients can reply NO to cancel.\n\n## What to do next\n- [ ] Send the provider's price sheet to Maya (by {+1})\n- [ ] Sam: try two-way replies with the provider (by {+3})\n\n## Open questions\n- Do patients need to confirm by reply?`),MTG('m2','Fern Capital, second call','raise',1,'09:15',['priya'],'later','')]},
  acct:{later:AC_LATER,label:'An accountant with clients',line:'Clients, documents, deadlines',word:'Clients',
    projects:[PR('mwale','Mwale Hardware year end','MWALE','#e0655f','File the year-end accounts on time.','propose',20),PR('salon','Grace’s salon','SALON','#8a66cc','Payroll right, receipts in order.','safe',30),PR('trust','Youth trust report','TRUST','#4f8fd8','Send the donor a report that reconciles.','watch',10)],
    people:[H('joseph','Joseph Mwale','Hardware shop owner','#2f8f6b','#d9b46a'),H('grace','Grace Phiri','Salon owner','#8a66cc',null),H('lena','Lena Zulu','Trust director','#e0655f',null)],
    sources:[S_('s1','mwale','Email thread: year end for Mwale Hardware','Email',5,AC_EMAIL),S_('s2','mwale','VAT and the delivery truck','Gemini',2,AC_AI),S_('s3','salon','Voice note: call with Grace','You, spoken',1,AC_VOICE),S_('s4','trust','Youth trust: quarterly report','Claude',3,AC_NGO)],
    meetings:[MTG('m1','Stock count check-in','mwale',0,'11:00',['joseph'],'next',`# Stock count check-in\nTranscript of the meeting.\n\n## What was said\nJoseph said the count moves to the weekend. The truck is in the business name.\n\n## Key facts\n- Stock count date: {+6}\n\n## Decisions\n- We agreed Joseph photographs every count sheet.\n\n## What to do next\n- [ ] Joseph: send photos of the count sheets (by {+7})\n- [ ] Send Joseph a blank count sheet (by {+2})`),MTG('m2','Trust board update','trust',1,'14:00',['lena'],'later','')]},
  shop:{later:SH_LATER,label:'A small business owner',line:'A bakery: stalls, suppliers, orders',word:'Jobs',
    projects:[PR('stall','Second bread stall','STALL','#e0655f','Open by the bus station without breaking the kitchen.','propose',25),PR('cake','Tembo wedding cake','CAKE','#8a66cc','Three tiers, on time, no nuts.','safe',9),PR('kitchen','Kitchen repairs','KITCHEN','#3f9a52','Keep the oven hot.','safe',14)],
    people:[H('chipo','Chipo Banda','Helps at the stall','#2f8f6b',null),H('tembo','Mrs Tembo','Customer','#8a66cc',null),H('daniel','Daniel Mumba','Repairs','#4f8fd8','#e0655f')],
    sources:[S_('s1','stall','Opening a second bread stall','ChatGPT',7,SH_PLAN),S_('s2','stall','Flour supplier: what Mr Banda offered','You, typed',2,SH_SUPPLIER),S_('s3','cake','Wedding cake order','Messages',3,SH_ORDERS),S_('s4','kitchen','Kitchen repairs','You, typed',4,SH_HOME)],
    meetings:[MTG('m1','Talk hours with Chipo','stall',0,'16:00',['chipo'],'next',`# Hours with Chipo\nTranscript of the meeting.\n\n## What was said\nChipo can start at half past five on weekdays but not Saturdays.\n\n## Key facts\n- Chipo start time: 5:30\n\n## Decisions\n- We agreed Chipo runs the new stall on weekdays.\n\n## What to do next\n- [ ] Find someone for Saturdays (by {+10})\n\n## Open questions\n- Who holds the cash box at the new stall?`)]}};
