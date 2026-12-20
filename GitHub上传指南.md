# 把小说和插件放到 GitHub（小说私密 / 插件公开）

这篇指南带你完成两件事：

- **小说** → 仓库 `ToPearl`，**私密（Private）**，只有你自己能看
- **插件** → 仓库 `bigeng`，**公开（Public）**，所有人能看

本地的准备工作（`.gitignore`、提交）已经做好，**你只需要在网页上点几下 + 执行几条命令**。

---

## 核心概念（30 秒看懂）

| 名词 | 是什么 |
|---|---|
| **仓库 Repository** | 一个项目在 GitHub 上的"网盘文件夹"，分公开和私密 |
| **Git** | 你电脑上管版本的工具，记录每次改动 |
| **GitHub** | 存仓库的网站 |
| **add** | 挑出这次要记录的改动 |
| **commit** | 给改动拍快照 + 写说明 |
| **push** | 把快照传到 GitHub |
| **Token** | 推送时的"密码"，代替账号密码 |

流程：`本地改文件 → add → commit → push → GitHub`。

---

## 第一步：生成访问令牌（Token）

推送时 GitHub 不再用账号密码，要用一个令牌。生成一次，以后都能用。

1. 打开 <https://github.com/settings/tokens>（需要登录你的账号 Diiiimple）
2. 点 **Generate new token** → **Generate new token (classic)**
3. 填写：
   - **Note（备注）**：随便写，比如 `笔耕和小说推送`
   - **Expiration（有效期）**：建议选 **No expiration**（永不过期），或选 90 天
   - **勾选权限**：找到 **`repo`** 这一项，**勾上它**（整组勾选即可，包含下面的子项）
4. 拉到最底部，点 **Generate token**
5. **立刻复制那串 token**（形如 `ghp_xxxxxxxxxxxxxxxxxxxx`）——页面刷新后就看不到了

> ⚠️ Token 等同于密码，**不要发给任何人、不要截图发网上**。下面命令里用到时，我们不会把它写进任何文件。

---

## 第二步：确认小说仓库是私密的

你已经有一个小说仓库 `ToPearl`（远程已连好）。先确认它是私密的：

1. 打开 <https://github.com/Diiiimple/ToPearl>
2. 看仓库名旁边有没有一个 **Private** 标签（灰色小徽章）
3. 如果显示的是 **Public**，**立刻改**：
   - 进仓库 → `Settings`（最右边标签）
   - 拉到最底部 **Danger Zone** → **Change repository visibility** → 选 **Make private** → 按提示确认

> 💡 我查过你的公开仓库列表是空的，`ToPearl` 大概率已经是私密的。这一步只是当面确认一下，图个安心。

---

## 第三步：新建插件的公开仓库 bigeng

1. 打开 <https://github.com/new>
2. 按下面填：
   - **Repository name**：`bigeng`
   - **Description**（可选）：`笔耕 - 小说写作统计插件（IntelliJ 平台）`
   - **可见性**：**一定选 Public**（这个是要分享给别人用的）
   - **Initialize this repository with**：**什么都不要勾**（不要勾 README、.gitignore、license）——因为本地已经有内容了，勾了会冲突
3. 点 **Create repository**
4. 建好后页面会显示一段地址，形如 `https://github.com/Diiiimple/bigeng.git`——待会儿要用

---

## 第四步：执行推送命令

在 PyCharm 的 Terminal（终端）里，或者任意命令行，依次执行。

### 4.1 先配置本机记住 Token（只需做一次）

在项目目录的终端里执行（把 `你的Token` 换成第一步复制的那串）：

```bash
git config --global credential.helper manager
```

这条让 Windows 记住凭据，第一次推送时会弹窗让你输，之后就不用再输。

### 4.2 推送小说（私密）

```bash
cd /d/Novel
git push -u origin Dagang
```

执行时会弹出认证窗口：
- 用户名：`Diiiimple`
- 密码：**粘贴你的 Token**（不是 GitHub 登录密码）

看到 `Everything up-to-date` 或一串上传进度就成功了。

### 4.3 推送插件（公开）

先告诉本地"远程仓库在哪"，再推送：

```bash
cd "/d/software/笔耕"
git remote add origin https://github.com/Diiiimple/bigeng.git
git push -u origin main
```

同样弹窗时输用户名 + Token。

---

## 第五步：验证

打开网页看结果：

- <https://github.com/Diiiimple/ToPearl> → 应显示 **Private**，里面有你的小说 `.md` 文件
- <https://github.com/Diiiimple/bigeng> → 应显示 **Public**，里面有源码、`使用说明.md`、`build.bat`

两个仓库互不干扰：别人访问 bigeng 看到的是插件，看不到你的小说；ToPearl 只有你自己能进。

---

## 以后怎么写完就传

小说每次改完：

```bash
cd /d/Novel
git add -A
git commit -m "写点东西"
git push
```

插件改完代码同理，进 `D:\software\笔耕` 执行同样三条。

> 💡 PyCharm 自带 Git 图形界面：右侧 `Git` 面板可以点选文件、提交、推送，不用记命令。想学的话我可以再讲。

---

## 常见问题

**Q：push 时提示 `Authentication failed`？**
A： Token 填错了或没勾 `repo` 权限。重新生成 Token，确认勾选了 `repo`。

**Q：提示 `remote: Repository not found`？**
A： 仓库名或用户名拼错了，或者 Token 没权限访问这个仓库（私密仓库必须 Token 所属账号有权限）。

**Q：插件仓库里会不会有我的小说？**
A： 不会。两个目录完全独立，插件仓库只有 `D:\software\笔耕` 下的源码。而且我已经检查过，源码和使用说明里没有你的名字、邮箱、本地路径。

**Q：`.tools`、`.gradle` 那些大文件会传上去吗？**
A： 不会。已写 `.gitignore` 排除，实测 272M 的 `.tools` 和所有缓存都被忽略。

**Q：那个 272M 的 `.tools` 别人构建插件时需要吗？**
A： 他们不需要——`build.bat` 的设计是让使用者直接用现成的 zip，不用自己构建。想自己构建的人按说明下载 Gradle 即可，不必把安装包塞进仓库。
