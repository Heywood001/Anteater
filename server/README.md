# Anteater payments server

A small server that sells the KES 20 day pass through Paystack (M-Pesa).
It runs on Vercel and keeps payments in Supabase. The app talks to it through
`PlanConfig.BACKEND_URL`.

## What it does

| Address | What it does |
| --- | --- |
| `POST /api/pay` | Sends the M-Pesa prompt to the customer's phone. Body: `{phone, device, account}` |
| `GET /api/pass?device=…&account=…` | Says until when this phone (or account) has unlimited downloads |
| `POST /api/paystack-webhook` | Paystack tells the server a payment went through |

Every payment is checked again with Paystack before a pass is given, and the
amount must be exactly KES 20. Phone numbers are not stored.

## Setting it up (one time)

1. **Paystack:** open an account at paystack.com as a Starter business (Kenya),
   with your ID and M-Pesa number, and finish the go-live checks.
2. **Supabase:** create a free project and run `schema.sql` in its SQL editor.
3. **Vercel:** import this repository with `server` as the root folder, then add
   these environment variables yourself in the Vercel project settings:
   - `PAYSTACK_SECRET_KEY` (Paystack, Settings, API Keys)
   - `SUPABASE_URL` and `SUPABASE_SERVICE_ROLE_KEY` (Supabase, Project Settings, API Keys: the secret or service_role key)
4. In Paystack, Settings, API Keys & Webhooks, set the webhook address to
   `https://<your-vercel-address>/api/paystack-webhook`.
5. Put `https://<your-vercel-address>` in `android/.../PlanConfig.kt` as `BACKEND_URL`
   and rebuild the app.

Keys never go in the code or in chat.
