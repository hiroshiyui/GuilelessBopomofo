>**聲明：** 本人已經離開軟體業，此專案僅能提供「維持與新版新酷音函式庫、新版 Android 相容性」此最小限度的維護更新，恕不再接受任何功能請求。
>
>**Statement:** I have left the software industry. This project will only provide minimal maintenance to ensure compatibility with new versions of the libchewing library and Android. No feature requests will be accepted.
>
>**声明：** 私はすでにソフトウェア業界を離れました。本プロジェクトは、新しいバージョンの libchewing ライブラリおよび Android との互換性を保つための最小限のメンテナンスのみを行い、機能追加のリクエストは一切受け付けません。

# Guileless Bopomofo 樸實注音鍵盤

<p align="center">
  <img src="./media/Screenshot_20261109_000829.png" alt="Screenshot of Guileless Bopomofo" width="160">
  <img src="./media/Screenshot_20261109_001100.png" alt="Screenshot of Guileless Bopomofo" width="160">
  <img src="./media/Screenshot_20261109_001501.png" alt="Screenshot of Guileless Bopomofo" width="160">
  <img src="./media/Screenshot_20261109_001503.png" alt="Screenshot of Guileless Bopomofo" width="160">
  <img src="./media/Screenshot_20261109_001505.png" alt="Screenshot of Guileless Bopomofo" width="160">
</p>

## About 這是啥 概要

A [Bopomofo](https://en.wikipedia.org/wiki/Bopomofo) software keyboard (aka input method editor) on Android, which is utilizing [libchewing](http://chewing.im/) for intelligent phonetic processing.

樸實注音鍵盤是 Android 平台上的[注音符號](https://zh.wikipedia.org/wiki/%E6%B3%A8%E9%9F%B3%E7%AC%A6%E8%99%9F)軟體鍵盤（輸入法編輯器），藉由[新酷音輸入法](http://chewing.im/)程式庫的輔助，提供自動選字處理機能。

素朴な注音符号入力キーボードは、Android 向けの[注音符号](https://ja.wikipedia.org/wiki/%E6%B3%A8%E9%9F%B3%E7%AC%A6%E5%8F%B7)ソフトウェアキーボード（インプットメソッドエディタ）です。[新酷音（libchewing）](http://chewing.im/)ライブラリを利用して、自動的な漢字変換を提供します。

<a href='https://f-droid.org/zh_Hant/packages/org.ghostsinthelab.apps.guilelessbopomofo/'><img alt="F-Droid立即下載" src="./media/badge_get-it-on-zh-tw.png"/></a>

Please only download and install this software from the F-Droid App repository mentioned above, or through [the APK packages released by this project](https://github.com/hiroshiyui/GuilelessBopomofo/releases), to ensure your information security.

請只在以上所示的 F-Droid App 發行庫，或透過[本專案釋出之 APK 安裝套件包](https://github.com/hiroshiyui/GuilelessBopomofo/releases)取得、安裝本軟體，以保障您的資訊安全。

情報セキュリティを守るため、本ソフトウェアは上記の F-Droid アプリリポジトリ、または[本プロジェクトが公開している APK パッケージ](https://github.com/hiroshiyui/GuilelessBopomofo/releases)からのみダウンロード・インストールしてください。

<strong>NOTICE:</strong> From 2025.09.08, this App is _not_ available on Google Play anymore.

<strong>敬請注意：</strong>自 2025.09.08 開始，本軟體<strong>不再</strong>於 Google Play 上架。

<strong>ご注意：</strong>2025.09.08 以降、本アプリは Google Play では<strong>配信されていません</strong>。

## Usage 使用 使い方

### Bopomofo keyboard layouts 注音鍵盤排列 注音キー配列

In case you don't know: "Dachen" is the most common keyboard layout, which arranges Bopomofo symbols sequentially in columns.

As for "Hsu's Bopomofo Layout" and "E-Ten 26-Keys", they are more ergonomic Bopomofo keyboard layouts. One of the reasons I developed this input method editor is that I want to use a consistent Hsu's Bopomofo Layout on both my computer and my phone.

"Compact DaChen" puts Bopomofo on a feature phone's number keys, in the classic Taiwanese phone arrangement (1: ㄅㄆㄇㄈ, 2: ㄉㄊㄋㄌ, 3: tones, and so on). Tap a key for its first symbol, or swipe up, right, left (or down, on 0) for the others; each key shows them at the edge you swipe towards. The first tone is the space key.

以防您不知道：「大千」就是市面上最常見的那種一列一列將注音符號依序排列的鍵盤。

至於「許氏鍵盤」與「倚天26鍵」、「大千26鍵」都是比較符合人體工學的三排式注音鍵盤排列，我之所以開發這個輸入法編輯器，原因之一，就是我想在電腦上、手機上使用一致的許氏鍵盤。

「精簡大千」則把注音符號放在傳統手機的數字鍵上，採用常見的臺灣手機注音排列（1：ㄅㄆㄇㄈ、2：ㄉㄊㄋㄌ、3：聲調，依此類推）。點按按鍵輸入第一個符號，往上、右、左滑動（0 鍵還可往下滑）輸入其他符號；每個按鍵都會在對應的滑動方向邊緣標示該符號。一聲請按空白鍵。

念のため：「大千式配列」は最も一般的なキーボード配列で、注音符号を列ごとに順番に並べたものです。

「許氏配列」「倚天26キー配列」「大千26キー配列」は、より人間工学に基づいた 3 段式の注音キーボード配列です。私がこのインプットメソッドエディタを開発した理由の一つは、パソコンでもスマートフォンでも同じ許氏配列を使いたかったからです。

「コンパクト大千（テンキー）」は、フィーチャーフォンの数字キーに注音符号を割り当てた、台湾の携帯電話でおなじみの配列です（1：ㄅㄆㄇㄈ、2：ㄉㄊㄋㄌ、3：声調、以下同様）。キーをタップすると最初の記号が、上・右・左（0 キーは下も）にスワイプするとほかの記号が入力されます。各キーには、スワイプする方向の端にその記号が表示されています。第一声はスペースキーで入力します。

### Physical keyboard 實體鍵盤 物理キーボード

Several common hotkeys:
  * Tap <kbd>Shift</kbd> (either one) on its own, or press <kbd>Shift</kbd> + <kbd>Space</kbd>: Switch between Bopomofo and Alphanumeric input modes.
  * <kbd>Alt</kbd> + <kbd>Space</kbd>: Switch between full-width and half-width character input modes.
  * <kbd>Alt</kbd> + <kbd>I</kbd>: Switch to other input methods.
  * <kbd>Shift</kbd> + <kbd>Enter</kbd> or <kbd>Alt</kbd> + <kbd>Enter</kbd>: Insert a line break, even where <kbd>Enter</kbd> would send or submit the text field (once the Bopomofo buffer is empty).
  * Long press <kbd>Right Shift</kbd>: Open the common punctuation candidate list. Use <kbd>←</kbd><kbd>→</kbd> arrow keys to switch pages.
  * The <kbd>`</kbd> key (top-left of the keyboard): Open the symbol candidate list for various categories. Use <kbd>←</kbd><kbd>→</kbd> arrow keys to switch pages.

幾個常用控制鍵：
  * 單獨輕按任一 <kbd>Shift</kbd> 鍵，或按 <kbd>Shift</kbd> + <kbd>空白鍵</kbd>：切換注音與英數字輸入模式
  * <kbd>Alt</kbd> + <kbd>空白鍵</kbd>：切換全形與半形
  * <kbd>Alt</kbd> + <kbd>I</kbd>：切換其他輸入法
  * <kbd>Shift</kbd> + <kbd>Enter</kbd> 或 <kbd>Alt</kbd> + <kbd>Enter</kbd>：換行，即使該文字欄位的 <kbd>Enter</kbd> 是送出或提交（注音緩衝區為空時）
  * 長按 <kbd>右 Shift</kbd>：開啟常用標點符號候選清單，按 <kbd>←</kbd><kbd>→</kbd> 鍵換頁
  * 鍵盤左上方的 <kbd>`</kbd> 鍵：開啟各種類別的符號候選清單，按 <kbd>←</kbd><kbd>→</kbd> 鍵換頁

主なショートカットキー：
  * いずれかの <kbd>Shift</kbd> キーだけを軽く押す、または <kbd>Shift</kbd> + <kbd>スペース</kbd>：注音と英数字の入力モードを切り替えます
  * <kbd>Alt</kbd> + <kbd>スペース</kbd>：全角と半角を切り替えます
  * <kbd>Alt</kbd> + <kbd>I</kbd>：他の入力方法に切り替えます
  * <kbd>Shift</kbd> + <kbd>Enter</kbd> または <kbd>Alt</kbd> + <kbd>Enter</kbd>：改行を入力します。<kbd>Enter</kbd> で送信・確定される入力欄でも改行できます（注音バッファが空のとき）
  * <kbd>右 Shift</kbd> を長押し：よく使う句読点の候補一覧を開きます。<kbd>←</kbd><kbd>→</kbd> キーでページを切り替えます
  * キーボード左上の <kbd>`</kbd> キー：各カテゴリの記号候補一覧を開きます。<kbd>←</kbd><kbd>→</kbd> キーでページを切り替えます

## Build 組建

1. Install the prerequisites:
    * [Git LFS](https://git-lfs.com/): libchewing's language model is stored in Git LFS. Install it (e.g. `sudo apt install git-lfs` or `brew install git-lfs`), then turn it on once for your user account **before cloning**:
        ```bash
        git lfs install
        ```
    * CMake 3.27 or later, `make` and a C compiler on your machine
    * [rustup](https://rustup.rs/): the build does not install it, and stops with a message if it is missing; with rustup in place, the build installs the Rust toolchain and Android targets pinned in `app/rust-toolchain.toml` itself
1. Get source code:
    ```bash
    git clone --recursive https://github.com/hiroshiyui/GuilelessBopomofo.git
    ```
    * If you cloned before turning Git LFS on, or the build stops with "File is a Git LFS pointer", fetch the language model files:
        ```bash
        git -C app/src/main/cpp/libs/libchewing/data lfs pull
        ```
    * Updating an existing checkout, bring the submodules along too: `git submodule update --init --recursive`
1. Build it:
    * Import this project into Android Studio, then run **"Build -> Make Project"**, or...
    * execute `./gradlew :app:assembleDebug` or `./gradlew :app:assembleRelease` from shell command line
1. Locate the generated APK files from `./app/build/outputs/apk/debug/` or `./app/build/outputs/apk/release/`, named like `org.ghostsinthelab.apps.guilelessbopomofo_v<version>-debug.apk`
    * A release build without your own signing configuration comes out as `…-release-unsigned.apk`, sign it before installing
1. Run the tests, if you like:
    * `./gradlew :app:test` runs the unit tests on your machine
    * `./gradlew :app:connectedAndroidTest -Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true` runs the instrumented tests on a connected, unlocked device or emulator; a few of them switch the device's keyboard to Guileless Bopomofo and type on it, and the flag keeps the app installed afterwards
1. Enjoy!

## Acknowledgements 感謝有您

* [Chewing contributors](http://chewing.im/about.html) 沒有這些高手維護新酷音，就沒有這個衍生的產品
* [Bobby Tung](https://bobtung.medium.com/) 推薦我精緻的注音符號字型
* [Wen-Chun Lin](https://github.com/cataska) 在我失意落魄時（雖說至今依然），多次從台北開車來宜蘭找我吃飯聊天
* [Jim Huang (jserv)](https://github.com/jserv) 從[很久很久以前](https://ghostsinthelab.org/2013/05/03/%e7%ad%86%e8%a8%98%ef%bc%9a%e7%b7%a8%e5%87%ba%e7%b5%a6-arm-linux-androideabi-%e7%94%a8%e7%9a%84-libchewing/)就鼓勵我把這個專案做出來，後來還贊助了我一大筆款項，讓我在遭逢筆電故障、有如窮途末路時，有錢可以組一台桌機繼續戰鬥
* [StarForcefield](https://starforcefield.wordpress.com/) 他寫的[新酷音範例程式](https://starforcefield.wordpress.com/2012/08/13/%e6%8e%a2%e7%b4%a2%e6%96%b0%e9%85%b7%e9%9f%b3%e8%bc%b8%e5%85%a5%e6%b3%95%ef%bc%9a%e4%bd%bf%e7%94%a8libchewing/)文章，啟發了我驗證跨平台編譯、執行 PoC 程式的可行性與效用
* [Weizhong Yang (zonble)](https://github.com/zonble) 如果沒有他推坑我實作支援實體鍵盤，我其實本來不想要做，您各位能爽爽用（或不爽卻湊合著、忍著用）實體鍵盤，請先謝謝他
* My dear friends, my family, and my wife.
