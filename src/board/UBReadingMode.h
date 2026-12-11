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

#pragma once

#include <QObject>
#include <QPointer>

class QWidget;
class UBMainWindow;
class UBReadingBar;

/**
 * @brief Distraction-free reading mode inspired by ReadEra: hides menus,
 * tabs, toolbars, thumbnails and zoom, tints the pages in a warm yellowish
 * sepia tone by default (with quick switching between Sepia, Dark and Normal),
 * and shows a discreet floating bar at the bottom with page indicator, read
 * aloud controls, the text highlighter and an exit button.
 */
class UBReadingMode : public QObject
{
    Q_OBJECT

public:
    enum class Tone
    {
        Sepia,
        Dark,
        Normal
    };

    explicit UBReadingMode(UBMainWindow* mainWindow, QObject* parent = nullptr);
    ~UBReadingMode() override;

    bool isEnabled() const;
    Tone tone() const;

    /** @brief True while any Reading mode instance is active, so palettes stay hidden on resize. */
    static bool isActive();

    /** @brief Edge of the board where the reading bar sits (Qt::TopEdge, BottomEdge, LeftEdge or RightEdge). */
    static int barEdge();
    static void setBarEdge(int edge);

public slots:
    void setEnabled(bool enabled);
    void setTone(Tone tone);
    void cycleTone();

signals:
    void enabledChanged(bool enabled);

protected:
    bool eventFilter(QObject* watched, QEvent* event) override;

private:
    void ensureBar();
    void placeBar();
    void updateToolState();
    void setHighlightActive(bool active);
    QWidget* pagesSidebar() const;

    UBMainWindow* mMainWindow{nullptr};
    QPointer<UBReadingBar> mBar;
    bool mEnabled{false};
    Tone mTone{Tone::Sepia};

    int mPreviousTool{0};
    bool mWasMenuBarVisible{true};
    bool mWasToolBarVisible{true};
    bool mWasStylusVisible{true};
    bool mWasZoomVisible{true};
    bool mWasSidebarVisible{true};
};
