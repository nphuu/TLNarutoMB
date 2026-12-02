#!/usr/bin/env python3
"""Serve a built APK over local Wi-Fi so any phone on the same LAN can download it directly."""
import http.server
import os
import socket
import sys
import urllib.parse


def local_lan_ip() -> str:
    s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    try:
        s.connect(("8.8.8.8", 80))
        return s.getsockname()[0]
    except Exception:
        return "127.0.0.1"
    finally:
        s.close()


def main() -> None:
    apk = sys.argv[1] if len(sys.argv) > 1 else "Naruto-Mobile-Dich.apk"
    if not os.path.isfile(apk):
        sys.exit(f"Không tìm thấy file APK: {apk}")

    folder = os.path.dirname(os.path.abspath(apk)) or "."
    filename = os.path.basename(apk)
    os.chdir(folder)

    ip = local_lan_ip()
    port = 8080
    url = f"http://{ip}:{port}/{urllib.parse.quote(filename)}"
    print(f"\n[Mở trình duyệt điện thoại (cùng Wi-Fi) truy cập link sau để tải APK]:\n  {url}\n")
    print("Nhấn Ctrl+C để dừng sau khi tải xong.")

    handler = http.server.SimpleHTTPRequestHandler
    handler.extensions_map[".apk"] = "application/vnd.android.package-archive"
    with http.server.ThreadingHTTPServer(("0.0.0.0", port), handler) as httpd:
        httpd.serve_forever()


if __name__ == "__main__":
    main()
