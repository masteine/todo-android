const repository = "https://github.com/masteine/todo-android";
const releasesApi = "https://api.github.com/repos/masteine/todo-android/releases?per_page=100";
const dateFormat = new Intl.DateTimeFormat("uk-UA", { dateStyle: "long", timeZone: "Europe/Kyiv" });
const sizeFormat = new Intl.NumberFormat("uk-UA", { maximumFractionDigits: 1 });

const download = document.querySelector("#download-apk");
const downloadInfo = document.querySelector("#download-info");
const releaseStatus = document.querySelector("#release-status");
const releaseList = document.querySelector("#release-list");
const retry = document.querySelector("#retry");

async function publishedReleases() {
  const releases = [];
  let url = releasesApi;

  while (url) {
    const response = await fetch(url, { headers: { Accept: "application/vnd.github+json" } });
    if (!response.ok) throw new Error(`GitHub Releases: ${response.status}`);

    const page = await response.json();
    releases.push(...page.filter((release) => !release.draft && release.published_at));
    url = response.headers.get("link")?.match(/<(https:\/\/api\.github\.com\/[^>]+)>;\s*rel="next"/)?.[1];
  }

  return releases.sort((left, right) => Date.parse(right.published_at) - Date.parse(left.published_at));
}

function releaseApk(release) {
  const available = release.assets.filter((asset) =>
    asset.state === "uploaded" &&
    /\.apk$/i.test(asset.name) &&
    asset.browser_download_url.startsWith(`${repository}/releases/download/`),
  );
  return available.find((asset) => asset.name === `todo-android-${release.tag_name}.apk`) ?? available[0];
}

function element(tag, content, className) {
  const node = document.createElement(tag);
  node.textContent = content;
  if (className) node.className = className;
  return node;
}

function releaseNotes(markdown) {
  const notes = document.createDocumentFragment();
  let list;

  for (const line of markdown.trim().split(/\r?\n/)) {
    const heading = /^#{1,6}\s+(.+)$/.exec(line);
    const bullet = /^\s*[-*+]\s+(.+)$/.exec(line);
    if (bullet) {
      if (!list) {
        list = document.createElement("ul");
        notes.append(list);
      }
      list.append(element("li", bullet[1]));
      continue;
    }

    list = undefined;
    if (line.trim()) notes.append(element(heading ? "h3" : "p", heading?.[1] ?? line));
  }

  return notes;
}

function releaseRow(release, apk, open) {
  const entry = document.createElement("details");
  entry.className = "release";
  entry.open = open;

  const summary = document.createElement("summary");
  const date = element("time", dateFormat.format(new Date(release.published_at)), "release-date");
  date.dateTime = release.published_at;
  summary.append(element("span", release.tag_name, "release-version"), date);
  if (release.prerelease) summary.append(element("span", "Тестовий реліз", "release-date"));

  const body = element("div", "", "release-body");
  body.append(releaseNotes(release.body?.trim() || "Опис змін відсутній."));

  const links = element("div", "", "release-links");
  if (apk) {
    const fileLink = element("a", "Завантажити APK");
    fileLink.href = apk.browser_download_url;
    links.append(fileLink);
  }
  const github = element("a", "Реліз на GitHub");
  github.href = `${repository}/releases/tag/${encodeURIComponent(release.tag_name)}`;
  links.append(github);
  body.append(links);
  entry.append(summary, body);
  return entry;
}

async function loadReleases() {
  retry.hidden = true;
  releaseStatus.textContent = "Завантажуємо релізи…";
  downloadInfo.textContent = "Перевіряємо останню версію…";

  try {
    const releases = (await publishedReleases()).map((release) => ({ release, apk: releaseApk(release) }));
    const latest = releases.find(({ release, apk }) => !release.prerelease && apk);

    releaseList.replaceChildren(...releases.map(({ release, apk }, index) => releaseRow(release, apk, index === 0)));
    releaseStatus.textContent = releases.length ? "" : "Опублікованих релізів поки немає.";

    if (latest) {
      const { release, apk } = latest;
      download.href = apk.browser_download_url;
      download.removeAttribute("aria-disabled");
      downloadInfo.textContent = `${release.tag_name} · ${sizeFormat.format(apk.size / (1024 * 1024))} МБ · Android 11+`;
    } else {
      downloadInfo.textContent = "Стабільний APK ще не опубліковано.";
    }
  } catch {
    releaseStatus.textContent = "Не вдалося завантажити історію змін.";
    downloadInfo.textContent = "Не вдалося перевірити останню версію.";
    retry.hidden = false;
  }
}

retry.addEventListener("click", loadReleases);
loadReleases();
