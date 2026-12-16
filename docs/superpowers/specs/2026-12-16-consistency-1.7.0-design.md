# 詩歌 1.7.0：一致、好找、歌詞優先（設計＋實作計畫）

使用者 2026-12-16 已看過前後對照圖並核准（「全部做完幫我發新版」）。首頁採 A（保留數字鍵盤）。基準 origin/master 6a704ab7（1.6.0）。
理念借自 Uber Eats：內容優先、每頁一個主按鈕、全 App 同一套清單列。**不做**：底部導覽、回首頁後續播、改停播規則。

## 不可退步
- 書名格字級、六書＋英文＋目錄八格、數字鍵盤、開啟鈕；直向首頁不捲動（HomeFit 既有退讓規則仍在：極小螢幕／大字級才縮鍵或捲動）。
- 換首即停播；所有既有功能都還找得到；觸控目標 ≥48dp；文字對比 ≥4.5:1（所有 preset、照片、深色）。
- 資料庫 schema 不變。新字串三份都要有（values、values-zh、values-b+zh+Hant），繁中用字符合恢復本標準，且字要在字型子集內（既有測試會擋）。
- 字級只用 TypeScale 五級，圓角只用 ShapeAppearance.Hymnal.*，顏色不得寫死（既有掃描測試會擋）。

## 共用基礎（Task 0，先做，兩條 lane 都從這個 commit 開始）
1. **主題根因**：`values/theme.xml`、`values-night/theme.xml` 沒有定義 M3 的 surface 系列，所以全 App 沒有自己上色的地方（搜尋、記錄、彈出選單、Aa 面板）都落到預設淡紫。補上暖中性色：colorSurface、colorOnSurface、colorSurfaceVariant、colorOnSurfaceVariant、colorSurfaceContainer(Lowest/Low/—/High/Highest)、colorSecondaryContainer、colorOnSecondaryContainer、colorOutline、colorOutlineVariant、android:colorBackground；AppTheme 與 AppTheme.Dialog 日夜各一份；色值放 colors_brand.xml（日、夜各一份）。colorPrimary 不變（對話框設計已定稿）。
2. **共用清單列** `res/layout/row_hymn.xml`＋`ui/row/HymnRow.kt`：
   - 左：48dp 寬標籤，上行書名短名（Caption）、下行號碼（Heading；附錄顯示「附3」）。中：詩名（Body 或 Heading，Kai，1 行 ellipsize）＋說明（Caption，1 行；搜尋 2 行）。右：選用的 48dp 圖示鈕（預設 GONE）。列高 ≥56dp；首頁用緊湊模式 48dp。
   - id：`row_book`、`row_no`、`row_title`、`row_sub`、`row_action`。`HymnRow.bind(ref, title, sub, colors)`；colors 由 PagePalette 推導（標籤底＝accent 淡染且文字 ≥4.5:1）。contentDescription 沿用 `HymnLabels.spoken`＋說明。
3. **完整詩名**：`AssetHymnTitles.fullTitleOf(text)`＝第 2 行原樣（含「頌讚三一神－」類別，不加（英n）），`lookupFull(type,no)` 共用 lookup 的路徑、繁簡、YB 交叉規則。以後所有清單列與首頁預覽都用它，與歌詞頁標題一致。既有 `titleOf`／`lookup` 保留給號碼預覽的英文註記等舊用途。單元測試。

## Lane A：首頁、搜尋、記錄與收藏、用詞
- **A1 首頁**
  - 拿掉 `btn_home_toc`（頂列）；八格內 `btn_toc` 留著。測試與 `tools/perf/release_smoke.sh` 改用 `btn_toc`（頁面內同名 id 注意區分）。
  - 預覽卡改一列：號碼在左、右邊靠左對齊「詩名（最多 2 行，Heading）＋說明一行（大本詩歌・英 56）」；未輸入時說明列顯示書名、詩名位置顯示提示。「也見於」狀態把標籤與 chips 排成同一橫列。高度仍由 PreviewHeightFitter 固定（任何狀態鍵盤不跳動），一般字級目標 ≤84dp。跳轉面板（PickerMode.JUMP）共用同一版面，不能壞。
  - 「最近」用 HymnRow 緊湊列（完整詩名＋時間）。HomeFit 新規則：有記錄時，第一筆的優先序高於「寬鬆間距」——鍵高維持 ≥48dp 前提下，放不下第一筆就先用 compact 間距再試；仍放不下才 0 筆。驗收：411×731dp、字級 1.0、有記錄 → 至少 1 筆；411×891dp → 至少 3 筆（標題列可縮到 40dp 視覺高、觸控仍 48dp）。HomeFitTest 先寫。
- **A2 搜尋**
  - 頁面用 PagePalette 上色；頂端一列：返回鍵＋輸入框（清除鈕），取代活動工具列（overlay 顯示時工具列不再露出目錄／設定鈕；MainChrome 的狀態列 inset、鍵盤 inset 要對）。SearchFragment 也被跳轉面板嵌入（SearchHost）：嵌入時版面與返回行為不得重複或失效。
  - 範圍 chip 文字改「大本詩歌」「全部詩歌本」。結果用 HymnRow（完整詩名＋最多 2 行片段），片段中符合查詢字串處標 accent 色（不分大小寫的字面比對；繁簡轉換後對不上就不標）。
  - 空查詢狀態：「最近搜尋」（最多 8 筆字串，點了就搜尋，附「清除」）與「最近開過」（最多 5 筆 HymnRow）。查詢字串在「開啟結果」或「按鍵盤搜尋鍵」時存入 SharedPreferences（去重、新的在前、trim、長度上限 50），純函式 `RecentSearches` 有單元測試。兩者都空才顯示原提示。
- **A3 記錄與收藏**
  - 同樣用 PagePalette＋自己的標題列（返回鍵）；三個分頁 tab 與空狀態上色。清單放圓角卡片（可重用 PageCardDecoration）。
  - 最近：完整詩名＋時間；詩名在 IO 執行緒查。垃圾桶改 ⋮（`row_action`），選單「加入歌單…」「刪除」；長按開同一選單；滑動刪除保留。刪除後 Snackbar「復原」，以原 timestamp 還原記錄。
  - 收藏：完整詩名＋日期，右側實心愛心取消收藏（沿用復原）。歌單分頁與歌單內頁清單同樣上色並用完整詩名；拖曳排序不得壞。
- **A4 用詞與閱讀一致**：書短名統一「新歌」「兒童」（簡體「新歌」「儿童」）：hymn_xb、hymn_er、hymn_title_mc_xb/er、說明文字；拿掉 hymn_yb 的 `<u>`。「應用介面主題」→「外觀」、「應用介面語言」→「語言」、「安卓權限設定」→「App 權限」，簡體、英文對應。也要更新 tools/zh_hant_ui_overrides.tsv（若繁中檔由工具產生）。
- 收藏圖示全 App 由星改愛心（`ic_sym_favorite`、`ic_sym_favorite_border`），A 負責新增圖檔與記錄頁，B 負責歌詞頁。**圖檔在 Task 0 就加好**。

## Lane B：歌詞頁與播放卡
- **B1 頂列**：首頁、收藏（愛心，空心／實心，contentDescription 隨狀態；狀態未知時停用）、加入（`btn_add`：popup「加入歌單…」「筆記（N）」）、Aa、下一首、更多。`btn_share`、`btn_lyrics_media` 移到 ⋮。收藏狀態沿用 FavoriteController；換頁時即時更新。
- **B2 ⋮ 選單**：分三組並加分隔線：跳轉…、分享、媒體設定｜譜色、閱讀設定、顯示/隱藏播放條｜線上英文歌詞、（刪除英文歌詞）、幫助。移除 回首頁、收藏、筆記、加入歌單（已在頂列）。
- **B3 Aa 面板**：背景、文字、滑桿、切換鈕用歌詞頁 UiTokens 上色；在面板內換主題要立刻重新上色。
- **B4 歌詞頁首**：號碼（36sp）與書名（Caption）同一行「5　大本詩歌」，接著詩名、韻律；頁首各行不吃 1.7 行距倍數，頁首到第一節間距 16dp。驗收：411×731dp、字級預設、工具列隱藏、大本 5，第一節節號在螢幕高度 1/3 以內。首頁→歌詞頁的號碼轉場、文字選取複製、英文歌詞、無歌詞（只有譜）都不能壞。
- **B5 播放卡**：
  - 第 1 列：詩名（完整寬）＋卡片 ⋮＋收合。卡片 ⋮：「連續播放下一首」（可勾選）、「在 YouTube 搜尋」。原 `playback_auto_stream` CheckBox 與 `btn_hymnSearch` 自版面移除，狀態改由控制器持有，行為不變；連播開啟時卡片 ⋮ 右上顯示小圓點。
  - 進度列、重播／播放／速度列不變。來源列四個等寬：未選＝無框淡底文字，已選＝surfaceTone 底＋accent 字（不再用實心 accent），不可用＝停用色。整張卡只有播放鍵是實心 accent。
  - 毛玻璃、收合膠囊、橫向 60% 高度上限照舊。

## 測試與發佈
- 純邏輯先寫失敗的 JVM 測試（HomeFit、RecentSearches、fullTitleOf、記錄復原、SheetState）。受影響的插樁測試更新步驟，不放寬行為斷言；列表見 `tools/affected-tests.sh`。
- 協調者整合後，api34b 跑受影響＋快速組；api24b 冒煙。截圖檢查：411×731 與 411×891、淺／深背景、照片背景、字級 1.3、橫向、平板寬度。
- 版本 1.7.0（versionCode 107000）、三語 changelog。走 PR → 合併 master → `tools/release.sh 1.7.0`。

## rev 2（Codex 第 1 輪：P1×1、P2×2，已納入）
- B5：刪兩個 id 的同一個 commit 必須重構 `MediaGuiController` 與 `PlayerCardStyle`（兩者現在無條件 findViewById）。
- 詩名規則：清單、首頁預覽、歌詞頁首、播放卡一律用第 2 行原樣；「（英n）」只出現在歌詞頁韻律行與首頁預覽的說明行。
- A3 復原：若同一首在 Snackbar 期間已重新開啟（有較新的 timestamp），不得以舊記錄覆寫。
