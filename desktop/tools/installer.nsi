; 行程足迹 · Windows 安装包（用 Linux 版 makensis 编译，无需 wine）
Unicode true
; 构建时用 -DROOT=<项目根目录> 传入，缺省为当前目录
!ifndef ROOT
  !define ROOT "."
!endif
!include "MUI2.nsh"
!include "FileFunc.nsh"

!addplugindir "/root/.cache/electron-builder/nsis/nsis-resources-3.4.1/plugins/x86-unicode"

!define APP_NAME "行程足迹"
!define APP_VERSION "1.0.0"
!define APP_PUBLISHER "xiaomingtx2012"
!define APP_EXE "行程足迹.exe"
!define UNINST_KEY "Software\Microsoft\Windows\CurrentVersion\Uninstall\TravelJournal"

Name "${APP_NAME}"
OutFile "${ROOT}/dist/setup-tmp.exe"
InstallDir "$LOCALAPPDATA\Programs\${APP_NAME}"
InstallDirRegKey HKCU "${UNINST_KEY}" "InstallLocation"
RequestExecutionLevel user
SetCompressor /SOLID lzma
SetCompressorDictSize 64
BrandingText "行程足迹 · 把走过的路收进票箱"

VIProductVersion "${APP_VERSION}.0"
VIAddVersionKey "ProductName" "${APP_NAME}"
VIAddVersionKey "FileDescription" "行程足迹 · Windows 桌面版 安装程序"
VIAddVersionKey "CompanyName" "${APP_PUBLISHER}"
VIAddVersionKey "LegalCopyright" "Copyright © 2026 ${APP_PUBLISHER}"
VIAddVersionKey "FileVersion" "${APP_VERSION}.0"
VIAddVersionKey "ProductVersion" "${APP_VERSION}.0"

!define MUI_ICON "${ROOT}/build/icon-nsis.ico"
!define MUI_UNICON "${ROOT}/build/icon-nsis.ico"
!define MUI_ABORTWARNING
!define MUI_WELCOMEPAGE_TITLE "安装 ${APP_NAME}"
!define MUI_WELCOMEPAGE_TEXT "把行程记在电脑上：\r\n\r\n·  和手机版用同一个备份文件或同一个 WebDAV 账号\r\n·  检票、撕票根、集票箱、分享海报，一个不少\r\n\r\n安装到当前用户，不需要管理员权限。"
!define MUI_DIRECTORYPAGE_TEXT_TOP "选择安装位置。安装包约占用 300 MB 磁盘空间。"
!define MUI_FINISHPAGE_RUN "$INSTDIR\${APP_EXE}"
!define MUI_FINISHPAGE_RUN_TEXT "立即打开行程足迹"
!define MUI_FINISHPAGE_TEXT "安装完成。手机上「设置 → 数据」导出的备份，可以直接在这里导入；也可以在设置里填同一个 WebDAV 账号实现自动同步。"

!insertmacro MUI_PAGE_WELCOME
!insertmacro MUI_PAGE_DIRECTORY
!insertmacro MUI_PAGE_INSTFILES
!insertmacro MUI_PAGE_FINISH

!insertmacro MUI_UNPAGE_CONFIRM
!insertmacro MUI_UNPAGE_INSTFILES

!insertmacro MUI_LANGUAGE "SimpChinese"

Section "Install"
  SetShellVarContext current

  ; 结束正在运行的实例，避免文件占用
  nsProcess::_FindProcess "${APP_EXE}"
  Pop $R0
  StrCmp $R0 "0" 0 done_kill
    nsProcess::_KillProcess "${APP_EXE}"
    Pop $R0
    Sleep 600
  done_kill:

  SetOutPath "$INSTDIR"
  File /r "${ROOT}/dist/win-unpacked/*"

  WriteUninstaller "$INSTDIR\Uninstall.exe"

  CreateShortCut "$DESKTOP\${APP_NAME}.lnk" "$INSTDIR\${APP_EXE}"
  CreateDirectory "$SMPROGRAMS\${APP_NAME}"
  CreateShortCut "$SMPROGRAMS\${APP_NAME}\${APP_NAME}.lnk" "$INSTDIR\${APP_EXE}"
  CreateShortCut "$SMPROGRAMS\${APP_NAME}\卸载 ${APP_NAME}.lnk" "$INSTDIR\Uninstall.exe"

  WriteRegStr HKCU "${UNINST_KEY}" "DisplayName" "${APP_NAME}"
  WriteRegStr HKCU "${UNINST_KEY}" "DisplayIcon" "$INSTDIR\${APP_EXE}"
  WriteRegStr HKCU "${UNINST_KEY}" "DisplayVersion" "${APP_VERSION}"
  WriteRegStr HKCU "${UNINST_KEY}" "Publisher" "${APP_PUBLISHER}"
  WriteRegStr HKCU "${UNINST_KEY}" "InstallLocation" "$INSTDIR"
  WriteRegStr HKCU "${UNINST_KEY}" "UninstallString" '"$INSTDIR\Uninstall.exe"'
  WriteRegStr HKCU "${UNINST_KEY}" "QuietUninstallString" '"$INSTDIR\Uninstall.exe" /S'
  WriteRegDWORD HKCU "${UNINST_KEY}" "NoModify" 1
  WriteRegDWORD HKCU "${UNINST_KEY}" "NoRepair" 1

  ${GetSize} "$INSTDIR" "/S=0K" $0 $1 $2
  IntFmt $0 "0x%08X" $0
  WriteRegDWORD HKCU "${UNINST_KEY}" "EstimatedSize" "$0"
SectionEnd

Section "Uninstall"
  SetShellVarContext current

  nsProcess::_FindProcess "${APP_EXE}"
  Pop $R0
  StrCmp $R0 "0" 0 done_kill_u
    nsProcess::_KillProcess "${APP_EXE}"
    Pop $R0
    Sleep 600
  done_kill_u:

  Delete "$DESKTOP\${APP_NAME}.lnk"
  Delete "$SMPROGRAMS\${APP_NAME}\${APP_NAME}.lnk"
  Delete "$SMPROGRAMS\${APP_NAME}\卸载 ${APP_NAME}.lnk"
  RMDir "$SMPROGRAMS\${APP_NAME}"

  DeleteRegKey HKCU "${UNINST_KEY}"

  SetOutPath "$TEMP"
  Delete "$INSTDIR\Uninstall.exe"
  RMDir /r "$INSTDIR"

  MessageBox MB_YESNO|MB_ICONQUESTION "是否一并删除本机的行程数据？$\r$\n$\r$\n位置：$APPDATA\${APP_NAME}$\r$\n删除后无法恢复，如果只是重装建议选「否」。" IDNO keep_data
    RMDir /r "$APPDATA\${APP_NAME}"
  keep_data:
SectionEnd
