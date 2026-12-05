"""密钥与个人信息（PII）静态扫描。

检查项：
1. 私钥 / 云厂商 AK / GitHub Token / OpenAI Key 等高危模式；
2. 配置文件与 SQL 中的明文口令（排除 ${ENV} 占位与环境变量引用）；
3. 代码与文档中的真实手机号、身份证号、非 example 域邮箱。

用法：python scripts/check_secrets.py
退出码：0 干净；1 发现疑似泄露。
"""
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SKIP_DIRS = {".git", "target", "node_modules", ".idea", ".vscode", "backups"}
TEXT_EXT = {".java", ".yml", ".yaml", ".sql", ".sh", ".py", ".xml", ".md",
            ".properties", ".json", ".env", ".example", ".conf", ".txt", ""}

PATTERNS = [
    ("私钥", re.compile(r"-----BEGIN (RSA |EC |OPENSSH |DSA )?PRIVATE KEY-----")),
    ("AWS AK", re.compile(r"\bAKIA[0-9A-Z]{16}\b")),
    ("GitHub Token", re.compile(r"\b(ghp_[A-Za-z0-9]{30,}|github_pat_[A-Za-z0-9_]{30,})\b")),
    ("OpenAI Key", re.compile(r"\bsk-[A-Za-z0-9]{32,}\b")),
    ("Slack Token", re.compile(r"\bxox[baprs]-[A-Za-z0-9-]{10,}\b")),
    ("中国大陆手机号", re.compile(r"(?<!\d)1[3-9]\d{9}(?!\d)")),
    ("身份证号", re.compile(r"(?<!\d)\d{17}[\dXx](?!\d)")),
]

# 形如 password: xxx / password = 'xxx'，但允许 ${ENV} / $VAR / 空值 / 占位说明
PLAINTEXT_PASSWORD = re.compile(
    r"""(?i)\b(password|passwd|secret|token)\s*[:=]\s*['"]?(?!\$\{)(?!\s*$)([^\s'"#{,}]{6,})""")

ALLOW_PASSWORD_VALUES = {
    "password:", "password=", "changeme", "change-me", "replace", "placeholder",
    "redacted", "***", "xxxxxx", "your-password",
}

# 允许出现的占位/示例邮箱域名，以及文档中的代码托管地址（git@github.com:...）
ALLOW_EMAIL_DOMAINS = ("example.com", "example.org", "aislp.local", "localhost",
                       "github.com", "gitlab.com", "bitbucket.org")
EMAIL = re.compile(r"[A-Za-z0-9._%+-]+@([A-Za-z0-9.-]+\.[A-Za-z]{2,})")


def iter_files():
    for dirpath, dirnames, filenames in os.walk(ROOT):
        dirnames[:] = [d for d in dirnames if d not in SKIP_DIRS]
        for name in filenames:
            ext = os.path.splitext(name)[1].lower()
            if ext in TEXT_EXT:
                yield os.path.join(dirpath, name)


def rel(path):
    return os.path.relpath(path, ROOT).replace("\\", "/")


def main():
    problems = []
    scanned = 0
    for path in iter_files():
        try:
            with open(path, encoding="utf-8", errors="ignore") as handle:
                lines = handle.readlines()
        except OSError:
            continue
        scanned += 1
        for lineno, line in enumerate(lines, start=1):
            stripped = line.strip()
            if stripped.startswith("#") and "-----BEGIN" not in line:
                # 注释里允许出现占位说明，但仍拦截高危串
                pass
            for label, pattern in PATTERNS:
                if pattern.search(line):
                    problems.append(f"{rel(path)}:{lineno} 命中「{label}」")
            match = PLAINTEXT_PASSWORD.search(line)
            if match:
                value = match.group(2).strip()
                lowered = value.lower()
                if (value.startswith("${") or value.startswith("$")
                        or lowered in ALLOW_PASSWORD_VALUES
                        or lowered.startswith("change-me")
                        or lowered.startswith("<")):
                    continue
                if path.endswith(("application.yml", ".sql", ".sh", ".properties")):
                    problems.append(f"{rel(path)}:{lineno} 疑似明文口令：{match.group(1)}")
            for domain in EMAIL.findall(line):
                if not any(domain.lower().endswith(allowed) for allowed in ALLOW_EMAIL_DOMAINS):
                    problems.append(f"{rel(path)}:{lineno} 疑似真实邮箱域名：{domain}")

    print(f"[INFO] 扫描文本文件 {scanned} 个")
    if problems:
        for item in problems[:50]:
            print(f"[FAIL] {item}")
        print(f"结论：FAIL（{len(problems)} 处疑似敏感信息）")
        return 1
    print("结论：ALL_OK（未发现密钥/口令/PII 泄露）")
    return 0


if __name__ == "__main__":
    sys.exit(main())
