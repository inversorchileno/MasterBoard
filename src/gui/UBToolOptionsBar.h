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

#include <QMap>
#include <QWidget>

class QHBoxLayout;
class QLabel;
class QPropertyAnimation;
class QScrollArea;
class QToolButton;
class UBToolOptionsPanel;

/**
 * @brief Shows the options of the selected tool in one row of the board
 * toolbar, so that they are always at hand without taking room on the board.
 *
 * Adapts the density of the current panel to the width available on any
 * screen resolution so all options stay visible at once without vertical
 * clipping. In extreme narrow windows where controls still overflow, edge
 * scroll buttons fade in smoothly when hovering near the bar edges.
 */
class UBToolOptionsBar : public QWidget
{
    Q_OBJECT

public:
    explicit UBToolOptionsBar(QWidget* parent = nullptr);

    void showTool(int tool);

    QSize sizeHint() const override;
    QSize minimumSizeHint() const override;

protected:
    bool event(QEvent* event) override;
    bool eventFilter(QObject* watched, QEvent* event) override;
    void showEvent(QShowEvent* event) override;
    void resizeEvent(QResizeEvent* event) override;

private:
    void onStylusToolChanged(int tool);
    void watchActiveScene();
    void onTextBoxChanged();
    int contentHeight() const;
    void updateBarHeight();
    void fitCurrentPanel();
    void positionScrollButtons();
    void updateHoverFromCursor();
    void updateScrollButtons();
    void setScrollButtonVisible(QToolButton* button, QPropertyAnimation* animation, bool visible);
    void scrollBy(int delta);

    QScrollArea* mScrollArea{nullptr};
    QWidget* mContent{nullptr};
    QHBoxLayout* mContentLayout{nullptr};
    QLabel* mNoOptions{nullptr};
    QMap<int, UBToolOptionsPanel*> mPanels;
    QMap<UBToolOptionsPanel*, int> mNaturalWidths;
    UBToolOptionsPanel* mCurrentPanel{nullptr};

    QToolButton* mScrollLeft{nullptr};
    QToolButton* mScrollRight{nullptr};
    QPropertyAnimation* mLeftFade{nullptr};
    QPropertyAnimation* mRightFade{nullptr};
    QPropertyAnimation* mScrollAnim{nullptr};
    int mBarHeight{0};
    bool mHovered{false};
    qreal mHoverX{0};
    bool mFitting{false};
    bool mWatchingApp{false};
};
