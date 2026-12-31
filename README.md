# ensk.study.japanese

桌面日语词汇学习应用，使用 Java 11、Swing 和 SQLite。窗口标题为 Ensk's Japanese，默认尺寸为 360 × 210 像素，启动后显示在主屏幕右下角。界面沿用 ensk.study.vocabulary 的深灰背景与白色文字，单词和明细显示在正中央，右下角仅显示剩余秒数数字。

启动时显示学习窗口和通知区域图标。主窗口使用非模态 `JDialog` 和 Windows 原生标题栏，不显示最大化按钮，窗口不显示在任务栏。按 Esc 或单击标题栏关闭按钮可将学习窗口隐藏到通知区域。左键单击通知区域图标可显示并置前窗口。右键单击图标会在点击位置上方打开主界面风格的 Exit 弹窗，点击弹窗外或按 Esc 可收起，点击 Exit 会退出程序。双击 `RUN.bat` 时，以批处理文件所在目录启动。

## 运行

安装 Java 11 和 Maven，在项目目录执行

```powershell
mvn -o -DskipTests package -q
java -jar target/ensk-study-japanese-1.0-SNAPSHOT-jar-with-dependencies.jar
```

也可以先打包，然后双击 `RUN.bat`。

首次启动会在当前启动目录创建 `japanese.db` 和 `vocabulary` 表。初始词汇包括「変化」，原始明细为「変化【1】（へんか / henka）：变化、改变。」，并以 7 次作为现有显示次数；另外三个练习词从 0 次开始。

## 配置

编辑 UTF-8 编码的 `esj.conf`，应用会在每次启动时读取：

```properties
db.path=japanese.db
window.always.on.top=0
window.width=360
window.height=210
window.x=
window.y=
window.opacity=1.0
display.seconds=15
display.romaji.reveal.seconds=5
display.word.font.size=21
display.detail.font.size=10
display.countdown.font.size=8
display.font.family=Yu Gothic UI
display.background.color.red=41
display.background.color.green=41
display.background.color.blue=41
display.text.color.red=255
display.text.color.green=255
display.text.color.blue=255
```

`db.path` 可以填写启动目录下的相对路径或 SQLite 数据库绝对路径。对于已有词库，使用 `vocabulary` 表和 `id`、`word`、`detail`、`times` 四个字段。应用会保留已有数据库的表和内容。将路径指向新数据库不会自动写入示例词。

`window.always.on.top=1` 时主窗口始终置顶。设为 `0`、留空或不填写时窗口不置顶；其他非空值会作为无效配置报错。

`window.width` 和 `window.height` 设置窗口外框的宽和高，单位为像素，最小为 240 × 150，留空或省略时使用默认的 360 × 210。运行时窗口尺寸固定。`window.x` 和 `window.y` 设置窗口左上角的桌面坐标，支持负数。坐标留空或省略时，横坐标和纵坐标分别按主屏幕可用区域距右边和下边 56 像素计算。

`window.opacity` 设置整个窗口的不透明度，包含内容和系统标题栏，范围为 0.0 到 1.0，默认 1.0。留空或省略时使用默认值，值越低窗口越透明。Windows 下通过原生分层窗口保留标准标题栏并应用透明度，其他系统使用 Java 窗口透明度支持。

默认倒计时为 15 秒。右下角只显示剩余秒数的数字，暂停时数字停止变化。将 `display.seconds` 改成正整数即可调整每条词汇的完整显示时间。

`display.romaji.reveal.seconds` 设置罗马字的揭示延迟，填写非负整数。缺省或留空时，每轮显示词汇后先用 `*****` 遮住明细首对括号内与假名配对的罗马字，经过 5 秒后显示原读音。填写 `0` 时立即显示。实际延迟最多为完整展示时长减 1 秒。暂停或隐藏到托盘时延迟进度冻结，换词或用方向键回看历史时从头计时。

使用 `display.word.font.size`、`display.detail.font.size` 和 `display.countdown.font.size` 分别调整单词、明细和倒计时的字号，字号范围为 1 到 200。使用 `display.font.family` 设置界面字体系列名称，填写计算机已安装的字体，例如 `Yu Gothic UI`。使用 `display.background.color.red`、`display.background.color.green` 和 `display.background.color.blue` 设置主界面背景 RGB 颜色，使用对应的 `display.text.color.*` 属性设置文字颜色，每个颜色通道范围为 0 到 255。默认背景为 RGB(41, 41, 41)，主界面文字为纯白色。窗口尺寸小于默认值时，单词和倒计时字体会相应缩放。明细优先使用配置字号，先根据字体的实际像素宽度换行，不按固定字数计算；各行左对齐，文本块整体居中。只有折行后的全部明细仍超出可用高度时，才会缩小字号。长单词和长明细会适应可用的显示区域。

## 学习规则

每条词汇按展示次数反比独立加权抽取，权重为 `1 / (times + 1)`。展示次数相同的词抽取概率相同，次数越少权重越高；例如 0 次词的权重是 2 次词的 3 倍。抽取新词时会排除当前词，只有一个词时仍可继续复习该词。

词汇完整显示到 0 秒后才增加一次 SQLite 学习次数，并自动换词。提前换词不会计数。SQLite 使用当前词的最新次数完成抽词。

| 快捷键 | 操作 |
| --- | --- |
| 空格 | 暂停或恢复倒计时 |
| 左键双击主界面内容区 | 暂停或恢复倒计时；按住左键拖动可移动窗口，拖动不切换状态 |
| 左方向键 | 回到上一条展示记录，并重新开始完整倒计时 |
| 右方向键 | 前进到历史记录，或者抽取下一个词 |
| Esc | 隐藏到通知区域，冻结当前倒计时 |

历史记录只在当前运行进程内保存。暂停后换词会保持暂停。窗口隐藏到通知区域期间不计时。恢复窗口后，倒计时从剩余时间继续，原本已暂停的仍保持暂停。窗口失焦不会改变倒计时。

## 数据库

建表和示例数据也记录在 `doc/DataBaseScript.sql`。应用首次初始化默认词库时使用相同的表定义。

写满完整展示时间后，应用会将次数原子加一。写入或抽词遇到错误时会停止自动轮播，并在窗口中显示原因。
