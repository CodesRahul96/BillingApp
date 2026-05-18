#!/bin/bash

# build.sh - Lightweight command-line builder and installer for Snack-Fast POS
# Designed by Antigravity to bypass Android Studio GUI entirely.

set -e

# Terminal Colors
GREEN='\033[0;32m'
BLUE='\033[0;34m'
YELLOW='\033[1;33m'
RED='\033[0;31m'
NC='\033[0m' # No Color

echo -e "${BLUE}===============================================${NC}"
echo -e "${BLUE}       Snack-Fast POS - Terminal Builder       ${NC}"
echo -e "${BLUE}===============================================${NC}"

# 1. Environment Checks
echo -e "\n${BLUE}[*] Checking requirements...${NC}"

# Check Java
if ! command -v java &> /dev/null; then
    echo -e "${RED}[-] Error: Java (JDK 17+) is required but not found in your PATH.${NC}"
    echo -e "${YELLOW}    Please install JDK 17 (e.g. 'sudo apt install openjdk-17-jdk').${NC}"
    exit 1
else
    java_ver=$(java -version 2>&1 | head -n 1)
    echo -e "${GREEN}[+] Java Found:${NC} $java_ver"
fi

# Check Android SDK
if [ -z "$ANDROID_HOME" ] && [ -d "$HOME/Android/Sdk" ]; then
    export ANDROID_HOME="$HOME/Android/Sdk"
fi

if [ -z "$ANDROID_HOME" ]; then
    echo -e "${YELLOW}[!] Warning: \$ANDROID_HOME environment variable is not set.${NC}"
    echo -e "${YELLOW}    If compile fails, set it using: export ANDROID_HOME=/path/to/android/sdk${NC}"
else
    echo -e "${GREEN}[+] Android SDK Found:${NC} $ANDROID_HOME"
fi

# 2. Determine compiler tool
COMPILER=""
if [ -f "./gradlew" ]; then
    COMPILER="./gradlew"
elif command -v gradle &> /dev/null; then
    COMPILER="gradle"
else
    echo -e "${YELLOW}[!] Gradle wrapper not found. Initializing Gradle wrapper...${NC}"
    if command -v gradle &> /dev/null; then
        gradle wrapper
        COMPILER="./gradlew"
    else
        echo -e "${RED}[-] Error: 'gradle' is not installed globally and gradlew is missing.${NC}"
        echo -e "${YELLOW}    Please install Gradle ('sudo apt install gradle') or copy standard wrapper files.${NC}"
        exit 1
    fi
fi

# 3. Compiling the Application
echo -e "\n${BLUE}[*] Starting Gradle compilation (assembleDebug)...${NC}"
echo -e "${YELLOW}    (First compile might take a moment to fetch dependencies)${NC}"

# Make sure gradle wrapper is executable if using it
if [ "$COMPILER" = "./gradlew" ]; then
    chmod +x ./gradlew
fi

# Execute the compilation
$COMPILER assembleDebug --no-daemon

# 4. Locate Compiled APK
APK_PATH="app/build/outputs/apk/debug/app-debug.apk"

if [ -f "$APK_PATH" ]; then
    echo -e "\n${GREEN}[+] BUILD SUCCESSFUL!${NC}"
    echo -e "${GREEN}[+] APK Location:${NC} $(pwd)/$APK_PATH"
    ls -lh "$APK_PATH"
else
    echo -e "\n${RED}[-] Error: Build succeeded but output APK was not found at $APK_PATH${NC}"
    exit 1
fi

# 5. Device Scanning and Auto-Deployment (Perfect for Waydroid!)
echo -e "\n${BLUE}[*] Scanning for connected Android devices or Waydroid...${NC}"

if ! command -v adb &> /dev/null; then
    echo -e "${YELLOW}[!] Warning: 'adb' is not installed. Skipping auto-install.${NC}"
    echo -e "${YELLOW}    Install adb ('sudo apt install adb') to enable direct Waydroid installation.${NC}"
    exit 0
fi

# List connected devices
devices=$(adb devices | grep -v "List" | grep "device" || true)

if [ -z "$devices" ]; then
    echo -e "${YELLOW}[!] No connected devices or running Waydroid container detected.${NC}"
    echo -e "${YELLOW}    To deploy to Waydroid, make sure Waydroid is running, then run this build script.${NC}"
    exit 0
fi

echo -e "${GREEN}[+] Connected devices detected:${NC}"
echo "$devices"

# Prompt for automatic installation
echo -e "\n${YELLOW}Would you like to install the Snack-Fast POS APK onto the device(s)? (Y/n)${NC}"
read -r response
response=${response,,} # convert to lowercase

if [[ "$response" =~ ^(yes|y|"") ]]; then
    echo -e "${BLUE}[*] Deploying APK to device(s)...${NC}"
    adb install -r "$APK_PATH"
    echo -e "${GREEN}[+] Installation Complete! The app is now ready to launch on your device/Waydroid.${NC}"
else
    echo -e "${BLUE}[*] Skipped installation. You can deploy it manually anytime using:${NC}"
    echo -e "    adb install -r $APK_PATH"
fi
