/*
 * Copyright (C) 2015-2026 Département de l'Instruction Publique (DIP-SEM)
 *
 * This file is part of OpenBoard.
 *
 * OpenBoard is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, version 3 of the License,
 * with a specific linking exception for the OpenSSL project's
 * "OpenSSL" library (or with modified versions of it that use the
 * same license as the "OpenSSL" library).
 *
 * OpenBoard is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with OpenBoard. If not, see <http://www.gnu.org/licenses/>.
 */

#include "UBPlatformUtils.h"

#include <QApplication>
#include <QClipboard>
#include <QCoreApplication>
#include <QDir>
#include <QDirIterator>
#include <QFile>
#include <QFileInfo>
#include <QGuiApplication>
#include <QInputMethod>
#include <QJniObject>
#include <QLocale>
#include <QScreen>
#include <QStandardPaths>
#include <QWidget>

#include "core/UBApplication.h"

namespace
{
    QString bundleRoot()
    {
        return QStandardPaths::writableLocation(QStandardPaths::AppDataLocation) + QStringLiteral("/bundle");
    }

    void copyAssetDirectory(const QString& assetPath, const QString& targetPath)
    {
        QDir().mkpath(targetPath);
        QDirIterator it(assetPath, QDir::AllEntries | QDir::NoDotAndDotDot, QDirIterator::Subdirectories);

        while (it.hasNext())
        {
            const QString src = it.next();
            const QString rel = src.mid(assetPath.length());
            const QString dst = targetPath + rel;
            const QFileInfo info = it.fileInfo();

            if (info.isDir())
            {
                QDir().mkpath(dst);
            }
            else
            {
                QDir().mkpath(QFileInfo(dst).absolutePath());
                QFile::remove(dst);
                QFile::copy(src, dst);
            }
        }
    }

    void unpackAssetsIfNeeded()
    {
        const QString root = bundleRoot();
        const QString stampFile = root + QStringLiteral("/.version");
        const QString currentVersion = QCoreApplication::applicationVersion();

        QFile stamp(stampFile);
        if (stamp.open(QIODevice::ReadOnly))
        {
            if (QString::fromUtf8(stamp.readAll()).trimmed() == currentVersion && QDir(root + "/etc").exists())
            {
                return;
            }
            stamp.close();
        }

        QDir().mkpath(root);
        for (const QString& dir : { QStringLiteral("etc"),
                                    QStringLiteral("i18n"),
                                    QStringLiteral("fonts"),
                                    QStringLiteral("customizations"),
                                    QStringLiteral("library") })
        {
            const QString assetDir = QStringLiteral("assets:/") + dir;
            if (QDir(assetDir).exists())
            {
                copyAssetDirectory(assetDir, root + QStringLiteral("/") + dir);
            }
        }

        if (stamp.open(QIODevice::WriteOnly | QIODevice::Truncate))
        {
            stamp.write(currentVersion.toUtf8());
        }
    }
}

void UBPlatformUtils::init()
{
    unpackAssetsIfNeeded();
    initializeKeyboardLayouts();
}

QString UBPlatformUtils::applicationResourcesDirectory()
{
    return bundleRoot();
}

QString UBPlatformUtils::applicationEtcDirectory()
{
    return bundleRoot() + QStringLiteral("/etc");
}

QString UBPlatformUtils::applicationTemplateDirectory()
{
    return bundleRoot() + QStringLiteral("/template");
}

void UBPlatformUtils::hideFile(const QString& filePath)
{
    Q_UNUSED(filePath);
}

void UBPlatformUtils::setFileType(const QString& filePath, unsigned long fileType)
{
    Q_UNUSED(filePath);
    Q_UNUSED(fileType);
}

void UBPlatformUtils::fadeDisplayOut()
{
}

void UBPlatformUtils::fadeDisplayIn()
{
}

QString UBPlatformUtils::translationPath(QString pFilePrefix, QString pLanguage)
{
    const QString qmPath = applicationResourcesDirectory() + QStringLiteral("/i18n/") + pFilePrefix + pLanguage + QStringLiteral(".qm");
    return QFileInfo::exists(qmPath) ? qmPath : QString();
}

QString UBPlatformUtils::systemLanguage()
{
    return QLocale::system().name();
}

bool UBPlatformUtils::hasSystemOnScreenKeyboard()
{
    return !hasPhysicalKeyboard();
}

void UBPlatformUtils::bringPreviousProcessToFront()
{
}

QString UBPlatformUtils::osUserLoginName()
{
    return QStringLiteral("android");
}

void UBPlatformUtils::hideMenuBarAndDock()
{
}

void UBPlatformUtils::setWindowNonActivableFlag(QWidget* widget, bool nonAcivable)
{
    Q_UNUSED(widget);
    Q_UNUSED(nonAcivable);
}

QString UBPlatformUtils::computerName()
{
    const QJniObject model = QJniObject::getStaticObjectField<jstring>("android/os/Build", "MODEL");
    return model.isValid() ? model.toString() : QStringLiteral("Android");
}

QString UBPlatformUtils::urlFromClipboard()
{
    if (QClipboard* clipboard = QApplication::clipboard())
    {
        return clipboard->text();
    }
    return QString();
}

QStringList UBPlatformUtils::availableTranslations()
{
    QStringList languages;
    const QDir dir(applicationResourcesDirectory() + QStringLiteral("/i18n"));
    const QStringList files = dir.entryList({ QStringLiteral("OpenBoard_*.qm") }, QDir::Files);

    for (const QString& file : files)
    {
        QString lang = file.mid(QStringLiteral("OpenBoard_").length());
        lang.chop(3); // ".qm"
        languages << lang;
    }

    return languages;
}

void UBPlatformUtils::setFrontProcess()
{
}

void UBPlatformUtils::showFullScreen(QWidget* pWidget)
{
    if (pWidget)
    {
        pWidget->showFullScreen();
    }
}

bool UBPlatformUtils::hideFromScreenCapture(QWidget* widget)
{
    Q_UNUSED(widget);
    return false;
}

bool UBPlatformUtils::startDictation()
{
    return false;
}

void UBPlatformUtils::showOSK(bool show)
{
    QInputMethod* im = QGuiApplication::inputMethod();
    if (!im)
    {
        return;
    }

    // Never force the virtual keyboard open when a physical keyboard is attached
    // (for example, a Samsung Galaxy Tab with its external keyboard cover).
    if (show && hasPhysicalKeyboard())
    {
        return;
    }

    if (show)
    {
        im->show();
    }
    else
    {
        im->hide();
    }
}

bool UBPlatformUtils::hasPhysicalKeyboard()
{
    const QJniObject context = QNativeInterface::QAndroidApplication::context();
    if (!context.isValid())
    {
        return false;
    }

    const QJniObject resources = context.callObjectMethod("getResources", "()Landroid/content/res/Resources;");
    if (!resources.isValid())
    {
        return false;
    }

    const QJniObject config = resources.callObjectMethod("getConfiguration", "()Landroid/content/res/Configuration;");
    if (!config.isValid())
    {
        return false;
    }

    // android.content.res.Configuration:
    // KEYBOARD_NOKEYS = 1, HARDKEYBOARDHIDDEN_NO = 1
    const jint keyboard = config.getField<jint>("keyboard");
    const jint hardKeyboardHidden = config.getField<jint>("hardKeyboardHidden");
    return (keyboard != 1) && (hardKeyboardHidden == 1);
}

QMargins UBPlatformUtils::androidSafeAreaMargins()
{
    const QJniObject activity = QNativeInterface::QAndroidApplication::context();
    if (!activity.isValid())
    {
        return QMargins();
    }

    const QJniObject window = activity.callObjectMethod("getWindow", "()Landroid/view/Window;");
    if (!window.isValid())
    {
        return QMargins();
    }

    const QJniObject decorView = window.callObjectMethod("getDecorView", "()Landroid/view/View;");
    if (!decorView.isValid())
    {
        return QMargins();
    }

    const QJniObject insets = decorView.callObjectMethod("getRootWindowInsets", "()Landroid/view/WindowInsets;");
    if (!insets.isValid())
    {
        return QMargins();
    }

    const qreal dpr = qApp && qApp->primaryScreen() ? qMax<qreal>(1.0, qApp->primaryScreen()->devicePixelRatio()) : 1.0;

    // API 30+: WindowInsets.Type.systemBars() (7) | displayCutout() (128) = 135.
    const jint sdkInt = QJniObject::getStaticField<jint>("android/os/Build$VERSION", "SDK_INT");
    if (sdkInt >= 30)
    {
        const QJniObject sysInsets = insets.callObjectMethod("getInsets", "(I)Landroid/graphics/Insets;", 7 | 128);
        if (sysInsets.isValid())
        {
            const int left = qRound(sysInsets.getField<jint>("left") / dpr);
            const int top = qRound(sysInsets.getField<jint>("top") / dpr);
            const int right = qRound(sysInsets.getField<jint>("right") / dpr);
            const int bottom = qRound(sysInsets.getField<jint>("bottom") / dpr);
            return QMargins(left, top, right, bottom);
        }
    }

    const int left = qRound(insets.callMethod<jint>("getSystemWindowInsetLeft") / dpr);
    const int top = qRound(insets.callMethod<jint>("getSystemWindowInsetTop") / dpr);
    const int right = qRound(insets.callMethod<jint>("getSystemWindowInsetRight") / dpr);
    const int bottom = qRound(insets.callMethod<jint>("getSystemWindowInsetBottom") / dpr);
    return QMargins(left, top, right, bottom);
}

void UBPlatformUtils::initializeKeyboardLayouts()
{
    nKeyboardLayouts = 0;
    keyboardLayouts = nullptr;
}

void UBPlatformUtils::destroyKeyboardLayouts()
{
    nKeyboardLayouts = 0;
    keyboardLayouts = nullptr;
}
