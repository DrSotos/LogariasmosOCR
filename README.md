# LogariasmosOCR

Review a Greek electricity bill in a responsive Angular form with light and dark themes. Upload a PDF or photo to suggest the account holder’s name, supply address, postcode, locality and supply number. You can also type everything in **without an API key**.

The Java backend validates the file and sends it to your selected vision model. The same instructions work across suppliers by using labels and context. Check the supply address against the original, especially when the mailing address differs.

**For a demo, use a synthetic bill.** Automatic reading sends the entire document to the selected provider. Each upload may incur charges. The app runs locally and has no login or database.

## 1. Open the project on Windows

Download the ZIP from **Code → Download ZIP**, extract it and open the folder containing **start.cmd**.

You need Windows 10 or 11 (64-bit), JDK 21, Maven 3.9.11 and Node.js 24.

<details>
<summary>Missing these tools? Click here for installation steps</summary>

Open Windows PowerShell, paste this block and press Enter. The launcher will find the tools automatically.

```powershell
$tools = "$env:LOCALAPPDATA\LogariasmosTools"
New-Item -ItemType Directory -Force $tools | Out-Null
curl.exe -fL "https://api.adoptium.net/v3/binary/version/jdk-21.0.13.1%2B2/windows/x64/jdk/hotspot/normal/eclipse" -o "$tools\jdk.zip"
curl.exe -fL "https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/3.9.11/apache-maven-3.9.11-bin.zip" -o "$tools\maven.zip"
curl.exe -fL "https://nodejs.org/dist/v24.19.0/node-v24.19.0-win-x64.zip" -o "$tools\node.zip"
foreach ($tool in 'jdk','maven','node') {
    tar.exe -xf "$tools\$tool.zip" -C $tools
}
```

</details>

## 2. Set up automatic reading (optional)

**For manual entry, skip to step 3.**

Copy [.env.example](.env.example) in the same folder and name the copy `.env`. If you already have `.env`, open it instead.

Choose one service and use its value for `AI_PROVIDER`.

| Service | AI_PROVIDER | Get an API key |
| --- | --- | --- |
| Google Gemini | `gemini` | [Google AI Studio](https://aistudio.google.com/api-keys) |
| OpenAI | `openai` | [OpenAI Platform](https://platform.openai.com/api-keys) |
| Claude | `anthropic` | [Claude Console](https://platform.claude.com/settings/keys) |

For example, to use Gemini, replace `replace_with_your_api_key` with your Gemini key and save the file.

```dotenv
AI_PROVIDER=gemini
AI_API_KEY=replace_with_your_api_key
```

Keep `.env` private. Never include it in screenshots or shared archives. The launcher passes the key to the backend as an environment variable.

## 3. Start the app

Double-click **start.cmd** and keep the window open. The first launch may take a few minutes. The browser opens at [localhost:4200](http://localhost:4200).

If you change your service or key, save `.env` and double-click **start.cmd** again.

## 4. Review and submit

1. Click **Επιλογή αρχείου** to upload a PDF, JPG or PNG up to 10 MiB, or type the details yourself. PDFs must be unencrypted and have at most 30 pages. Photos can be up to 50 megapixels.
2. Check all five fields against the bill. Correct any mistakes and fill in any blanks.
3. Click **Υποβολή στοιχείων**. The app checks the form and shows a confirmation. It does not save the bill or create a contract.

To stop the app, press **Ctrl+C** in the window you left open.

## Troubleshooting

If you see **WildFly stopped**, close the failed window and run **start.cmd** once. The launcher moves an incomplete server installation aside so Maven can rebuild it. Keep the window open until **Ready** appears. This can take several minutes.

If it fails again, check your internet connection and the tools in step 1. For startup details, run `mvn.cmd -B wildfly:run` from the `backend` folder with JDK 21 and Maven on your PATH.

<details>
<summary>For developers</summary>

Run `.\start.cmd` from the project folder in PowerShell. The launcher passes `AI_PROVIDER` and `AI_API_KEY` to the backend only.

Open [usage](http://localhost:4200/api/extract/usage) for totals since backend startup. `aiRequests` counts attempted calls. `reportedTokens` covers only `requestsWithUsage`. These numbers do not estimate charges.

Angular 21.2.27 and PrimeNG 21.1.10 use the [local proxy](frontend/proxy.conf.json) to forward `/api/**` to `http://127.0.0.1:8080` on WildFly 39.0.1.Final (Jakarta EE 10). See [frontend versions](frontend/package-lock.json) and [backend versions](backend/pom.xml).

Gemini Flash Lite, GPT-5.4 mini and Claude Haiku can read scanned PDFs and photos and return structured fields. Unclear fields may be left blank for review.

### Where to make changes

- [Upload area](frontend/src/app/upload/) and [editable form](frontend/src/app/review-form/)
- [Extraction instructions](backend/src/main/java/gr/bill/extraction/BillSchema.java) and [model settings](backend/src/main/java/gr/bill/config/ModelConfig.java)
- [Submission endpoint](backend/src/main/java/gr/bill/api/SubmissionResource.java)

### Local checks

With the tools on your PATH, run `mvn.cmd verify` in `backend`. In `frontend`, run `npm.cmd ci` followed by `npm.cmd run build`. These checks do not require a live API key.

</details>
