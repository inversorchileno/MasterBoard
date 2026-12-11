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

#include "UBToolOptionsBar.h"

#include <QCursor>
#include <QEasingCurve>
#include <QGraphicsOpacityEffect>
#include <QHBoxLayout>
#include <QHoverEvent>
#include <QLabel>
#include <QPropertyAnimation>
#include <QScrollArea>
#include <QScrollBar>
#ifdef Q_OS_ANDROID
#include <QScroller>
#include <QScrollerProperties>
#endif
#include <QTimer>
#include <QToolButton>
#include <QWheelEvent>

#include "board/UBBoardController.h"
#include "board/UBDrawingController.h"
#include "core/UB.h"
#include "core/UBApplication.h"
#include "domain/UBGraphicsScene.h"
#include "gui/UBTextBoxes.h"
#include "gui/UBTheme.h"
#include "gui/UBToolOptionsPanel.h"
#include "gui/UBToolOptionsPopup.h"

namespace
{
    constexpr qreal sMinScale = 0.42;
    constexpr int sScrollButtonWidth = 26;
    constexpr int sEdgeHoverZone = 80;

    /**
     * @brief Scroll area that never scrolls vertically; when horizontal
     * overflow remains on an extremely narrow window, the mouse wheel scrolls
     * horizontally instead.
     */
    class ToolOptionsScrollArea : public QScrollArea
    {
    public:
        explicit ToolOptionsScrollArea(QWidget* parent = nullptr)
            : QScrollArea(parent)
        {
            setWidgetResizable(true);
            setVerticalScrollBarPolicy(Qt::ScrollBarAlwaysOff);
            setHorizontalScrollBarPolicy(Qt::ScrollBarAlwaysOff);
            setFrameShape(QFrame::NoFrame);
        }

    protected:
        void wheelEvent(QWheelEvent* event) override
        {
            verticalScrollBar()->setValue(0);
            QScrollBar* hbar = horizontalScrollBar();

            if (!hbar || hbar->maximum() <= hbar->minimum())
            {
                event->ignore();
                return;
            }

            const QPoint pixels = event->pixelDelta();
            const QPoint angle = event->angleDelta();
            int delta = 0;

            if (!pixels.isNull())
            {
                delta = pixels.x() != 0 ? pixels.x() : pixels.y();
            }
            else if (!angle.isNull())
            {
                delta = (angle.x() != 0 ? angle.x() : angle.y()) / 2;
            }

            if (delta != 0)
            {
                hbar->setValue(hbar->value() - delta);
                event->accept();
                return;
            }

            event->ignore();
        }
    };
}

UBToolOptionsBar::UBToolOptionsBar(QWidget* parent)
    : QWidget(parent)
{
    setObjectName("toolOptionsBar");
    setAttribute(Qt::WA_Hover, true);
    setStyleSheet("QWidget#toolOptionsBar, QScrollArea, QWidget#toolOptionsContent { background: transparent; border: none; }"
                  "QLabel#noOptions { color: #9aa3b2; padding: 0 12px; }");
    setSizePolicy(QSizePolicy::Expanding, QSizePolicy::Fixed);
    updateBarHeight();

    mScrollArea = new ToolOptionsScrollArea(this);

    auto content = new QWidget(mScrollArea);
    mContent = content;
    content->setObjectName("toolOptionsContent");
    mContentLayout = new QHBoxLayout(content);
    mContentLayout->setContentsMargins(0, 0, 0, 0);
    mContentLayout->setAlignment(Qt::AlignVCenter);

    mNoOptions = new QLabel(tr("This tool has no options."), content);
    mNoOptions->setObjectName("noOptions");
    mContentLayout->addWidget(mNoOptions, 0, Qt::AlignVCenter);
    mContentLayout->addStretch();

    mScrollArea->setWidget(content);
#ifdef Q_OS_ANDROID
    QScroller::grabGesture(mScrollArea->viewport(), QScroller::LeftMouseButtonGesture);
    QScrollerProperties sp = QScroller::scroller(mScrollArea->viewport())->scrollerProperties();
    sp.setScrollMetric(QScrollerProperties::VerticalOvershootPolicy, QScrollerProperties::OvershootAlwaysOff);
    sp.setScrollMetric(QScrollerProperties::HorizontalOvershootPolicy, QScrollerProperties::OvershootAlwaysOff);
    sp.setScrollMetric(QScrollerProperties::DragStartDistance, 0.004);
    QScroller::scroller(mScrollArea->viewport())->setScrollerProperties(sp);
    connect(mScrollArea->horizontalScrollBar(), &QScrollBar::valueChanged, this, [this]() {
        mScrollArea->viewport()->update();
    });
#endif

    auto layout = new QHBoxLayout(this);
    layout->setContentsMargins(0, 0, 0, 0);
    layout->addWidget(mScrollArea);

    auto makeScrollButton = [this](const QString& glyph, bool left, QPropertyAnimation*& fadeAnim) {
        auto button = new QToolButton(this);
        button->setText(glyph);
        button->setFocusPolicy(Qt::NoFocus);
        button->setCursor(Qt::PointingHandCursor);
        button->setAutoRepeat(true);
        button->setAutoRepeatDelay(260);
        button->setAutoRepeatInterval(160);
        button->setProperty("targetVisible", false);

        const QString gradient = left
            ? QStringLiteral("qlineargradient(x1:0, y1:0, x2:1, y2:0, stop:0 rgba(32, 36, 43, 240), stop:0.75 rgba(32, 36, 43, 210), stop:1 rgba(32, 36, 43, 0))")
            : QStringLiteral("qlineargradient(x1:0, y1:0, x2:1, y2:0, stop:0 rgba(32, 36, 43, 0), stop:0.25 rgba(32, 36, 43, 210), stop:1 rgba(32, 36, 43, 240))");
        const QString hoverGradient = left
            ? QStringLiteral("qlineargradient(x1:0, y1:0, x2:1, y2:0, stop:0 rgba(58, 64, 75, 245), stop:0.8 rgba(58, 64, 75, 210), stop:1 rgba(58, 64, 75, 0))")
            : QStringLiteral("qlineargradient(x1:0, y1:0, x2:1, y2:0, stop:0 rgba(58, 64, 75, 0), stop:0.2 rgba(58, 64, 75, 210), stop:1 rgba(58, 64, 75, 245))");
        button->setStyleSheet(UBTheme::style(
            QStringLiteral("QToolButton { background: %1; color: #f0f0f0; border: none; font-size: 20px; font-weight: bold; padding: 0px; }"
                           "QToolButton:hover { background: %2; color: #ffffff; }")
                .arg(gradient, hoverGradient)));

        auto effect = new QGraphicsOpacityEffect(button);
        effect->setOpacity(0.0);
        button->setGraphicsEffect(effect);
        button->hide();

        fadeAnim = new QPropertyAnimation(effect, "opacity", this);
        fadeAnim->setDuration(180);
        fadeAnim->setEasingCurve(QEasingCurve::InOutQuad);
        connect(fadeAnim, &QPropertyAnimation::finished, this, [button]() {
            if (!button->property("targetVisible").toBool())
            {
                button->hide();
            }
        });

        return button;
    };

    mScrollLeft = makeScrollButton(QStringLiteral("\u2039"), true, mLeftFade);
    mScrollRight = makeScrollButton(QStringLiteral("\u203A"), false, mRightFade);

    mScrollAnim = new QPropertyAnimation(mScrollArea->horizontalScrollBar(), "value", this);
    mScrollAnim->setDuration(180);
    mScrollAnim->setEasingCurve(QEasingCurve::OutCubic);

    connect(mScrollLeft, &QToolButton::clicked, this, [this]() {
        scrollBy(-qMax(140, width() / 3));
    });
    connect(mScrollRight, &QToolButton::clicked, this, [this]() {
        scrollBy(qMax(140, width() / 3));
    });
    connect(mScrollArea->horizontalScrollBar(), &QScrollBar::valueChanged, this, &UBToolOptionsBar::updateScrollButtons);
    connect(mScrollArea->horizontalScrollBar(), &QScrollBar::rangeChanged, this, &UBToolOptionsBar::updateScrollButtons);

    connect(UBDrawingController::drawingController(), &UBDrawingController::stylusToolChanged,
            this, &UBToolOptionsBar::onStylusToolChanged);
}

void UBToolOptionsBar::showTool(int tool)
{
    // The line tool shares the options of the pen. A text box being
    // written shows the options of the text: once a text box is made,
    // the selector is chosen.
    int panelTool = (tool == UBStylusTool::Line) ? int(UBStylusTool::Pen) : tool;

    if (tool == UBStylusTool::Selector && UBTextBoxes::current())
    {
        panelTool = UBStylusTool::Text;
    }

    if (mCurrentPanel && mCurrentPanel == mPanels.value(panelTool))
    {
        fitCurrentPanel();
        return;
    }

    if (mCurrentPanel)
    {
        mCurrentPanel->hide();
        mCurrentPanel = nullptr;
    }

    // A tool without options says what to do with it, when it is not obvious.
    mNoOptions->setText(panelTool == UBStylusTool::Sound ? tr("Click on the page to record.")
                                                         : tr("This tool has no options."));

    if (!UBToolOptionsPopup::hasOptions(panelTool))
    {
        mNoOptions->show();
        mScrollArea->horizontalScrollBar()->setValue(0);
        mScrollArea->verticalScrollBar()->setValue(0);
        updateGeometry();
        updateScrollButtons();
        return;
    }

    if (!mPanels.contains(panelTool))
    {
        UBToolOptionsPanel* panel = UBToolOptionsPanel::create(panelTool, mNoOptions->parentWidget());

        if (!panel)
        {
            mNoOptions->show();
            updateGeometry();
            updateScrollButtons();
            return;
        }

        panel->setHorizontal();
        mContentLayout->insertWidget(0, panel, 0, Qt::AlignVCenter);
        mPanels.insert(panelTool, panel);
    }

    mNoOptions->hide();
    mCurrentPanel = mPanels.value(panelTool);
    mCurrentPanel->refresh();
    mCurrentPanel->show();
    mScrollArea->horizontalScrollBar()->setValue(0);
    mScrollArea->verticalScrollBar()->setValue(0);
    fitCurrentPanel();
    updateGeometry();
}

void UBToolOptionsBar::updateBarHeight()
{
    // Keep one uniform height across all tools so switching tools never shifts
    // the toolbar or canvas vertically, while fitting the tallest horizontal
    // panel (3-row shapes/emojis at 68 px + margins) with room for OS fonts.
    const int target = qMax(72, fontMetrics().height() + 54);

    if (mBarHeight != target)
    {
        mBarHeight = target;
        setFixedHeight(mBarHeight);
        updateGeometry();
    }
}

int UBToolOptionsBar::contentHeight() const
{
    return mBarHeight > 0 ? mBarHeight : 72;
}

QSize UBToolOptionsBar::sizeHint() const
{
    // Ask the toolbar for the natural width so all options fit when there is room,
    // while keeping a uniform height across all tools so nothing jumps or clips.
    const int widthHint = mCurrentPanel
                              ? mNaturalWidths.value(mCurrentPanel, mCurrentPanel->sizeHint().width())
                              : mContent->sizeHint().width();
    return QSize(qMax(120, widthHint), contentHeight());
}

QSize UBToolOptionsBar::minimumSizeHint() const
{
    // Small minimum width so the toolbar can shrink this bar instead of pushing
    // right-side page buttons off-screen, paired with the uniform bar height.
    return QSize(120, contentHeight());
}

bool UBToolOptionsBar::event(QEvent* event)
{
    switch (event->type())
    {
        case QEvent::FontChange:
        {
            updateBarHeight();
            break;
        }
        case QEvent::HoverEnter:
        case QEvent::HoverMove:
        {
            mHovered = true;
            mHoverX = static_cast<QHoverEvent*>(event)->position().x();
            updateScrollButtons();
            break;
        }
        case QEvent::HoverLeave:
        {
            mHovered = false;
            updateScrollButtons();
            break;
        }
        default:
            break;
    }

    return QWidget::event(event);
}

bool UBToolOptionsBar::eventFilter(QObject* watched, QEvent* event)
{
    if (watched == qApp && isVisible())
    {
        const QEvent::Type type = event->type();

        if (type == QEvent::MouseMove || type == QEvent::HoverMove || type == QEvent::Leave)
        {
            updateHoverFromCursor();
        }
    }

    return QWidget::eventFilter(watched, event);
}

void UBToolOptionsBar::updateHoverFromCursor()
{
    const QPoint local = mapFromGlobal(QCursor::pos());
    const bool inside = rect().contains(local);

    if (inside != mHovered || (inside && qAbs(local.x() - mHoverX) >= 1))
    {
        mHovered = inside;
        mHoverX = local.x();
        updateScrollButtons();
    }
}

void UBToolOptionsBar::showEvent(QShowEvent* event)
{
    QWidget::showEvent(event);

    if (UBApplication::boardController)
    {
        connect(UBApplication::boardController, &UBBoardController::activeSceneChanged,
                this, &UBToolOptionsBar::watchActiveScene, Qt::UniqueConnection);
        watchActiveScene();
    }

    showTool(UBDrawingController::drawingController()->stylusTool());
    QTimer::singleShot(0, this, &UBToolOptionsBar::fitCurrentPanel);
}

void UBToolOptionsBar::resizeEvent(QResizeEvent* event)
{
    QWidget::resizeEvent(event);
    positionScrollButtons();
    fitCurrentPanel();
}

void UBToolOptionsBar::fitCurrentPanel()
{
    if (mFitting)
    {
        return;
    }

    mFitting = true;

    const int available = mScrollArea->viewport()->width();

    if (mCurrentPanel && available > 0)
    {
        if (!mNaturalWidths.contains(mCurrentPanel))
        {
            mCurrentPanel->setToolbarScale(1.0);
            if (mCurrentPanel->layout())
            {
                mCurrentPanel->layout()->activate();
            }
            mNaturalWidths.insert(mCurrentPanel, mCurrentPanel->sizeHint().width());
        }

        const int natural = mNaturalWidths.value(mCurrentPanel);

        if (natural <= available)
        {
            mCurrentPanel->setToolbarScale(1.0);
        }
        else
        {
            qreal scale = qBound(sMinScale, qreal(available) / qreal(natural), 0.98);
            mCurrentPanel->setToolbarScale(scale);
            if (mCurrentPanel->layout())
            {
                mCurrentPanel->layout()->activate();
            }

            int actual = mCurrentPanel->sizeHint().width();

            // Refine once downward if fixed minimums made the first pass slightly too wide.
            if (actual > available && scale > sMinScale)
            {
                scale = qBound(sMinScale, scale * qreal(available - 4) / qreal(actual), 0.98);
                mCurrentPanel->setToolbarScale(scale);
                if (mCurrentPanel->layout())
                {
                    mCurrentPanel->layout()->activate();
                }
                actual = mCurrentPanel->sizeHint().width();
            }
            else if (actual < available - 36 && scale < 0.98)
            {
                // Disabling equalized widths can free a large chunk at once: reclaim unused room.
                const qreal bigger = qMin(0.98, scale * qreal(available - 4) / qreal(actual));
                mCurrentPanel->setToolbarScale(bigger);
                if (mCurrentPanel->layout())
                {
                    mCurrentPanel->layout()->activate();
                }

                if (mCurrentPanel->sizeHint().width() > available)
                {
                    mCurrentPanel->setToolbarScale(scale);
                    if (mCurrentPanel->layout())
                    {
                        mCurrentPanel->layout()->activate();
                    }
                }
            }
        }

        if (mContentLayout)
        {
            mContentLayout->activate();
        }
    }

    mScrollArea->verticalScrollBar()->setValue(0);
    updateGeometry();
    positionScrollButtons();
    updateScrollButtons();

    mFitting = false;
}

void UBToolOptionsBar::positionScrollButtons()
{
    const int h = height();
    mScrollLeft->setGeometry(0, 0, sScrollButtonWidth, h);
    mScrollRight->setGeometry(qMax(0, width() - sScrollButtonWidth), 0, sScrollButtonWidth, h);
}

void UBToolOptionsBar::updateScrollButtons()
{
    QScrollBar* hbar = mScrollArea->horizontalScrollBar();
    const bool overflow = hbar && hbar->maximum() > hbar->minimum();

    if (overflow && !mWatchingApp)
    {
        qApp->installEventFilter(this);
        mWatchingApp = true;
    }
    else if (!overflow && mWatchingApp)
    {
        qApp->removeEventFilter(this);
        mWatchingApp = false;
    }

    const bool canLeft = overflow && hbar->value() > hbar->minimum();
    const bool canRight = overflow && hbar->value() < hbar->maximum();
    const int edgeZone = qMin(sEdgeHoverZone, qMax(sScrollButtonWidth + 16, width() / 3));

    const bool showLeft = mHovered && canLeft && mHoverX <= edgeZone;
    const bool showRight = mHovered && canRight && mHoverX >= width() - edgeZone;

    setScrollButtonVisible(mScrollLeft, mLeftFade, showLeft);
    setScrollButtonVisible(mScrollRight, mRightFade, showRight);
}

void UBToolOptionsBar::setScrollButtonVisible(QToolButton* button, QPropertyAnimation* animation, bool visible)
{
    if (button->property("targetVisible").toBool() == visible)
    {
        return;
    }

    button->setProperty("targetVisible", visible);
    auto effect = qobject_cast<QGraphicsOpacityEffect*>(button->graphicsEffect());

    if (!effect)
    {
        button->setVisible(visible);
        return;
    }

    if (visible)
    {
        button->show();
        button->raise();
    }

    animation->stop();
    animation->setStartValue(effect->opacity());
    animation->setEndValue(visible ? 1.0 : 0.0);
    animation->start();
}

void UBToolOptionsBar::scrollBy(int delta)
{
    QScrollBar* hbar = mScrollArea->horizontalScrollBar();

    if (!hbar || hbar->maximum() <= hbar->minimum())
    {
        return;
    }

    const int target = qBound(hbar->minimum(), hbar->value() + delta, hbar->maximum());
    mScrollAnim->stop();
    mScrollAnim->setStartValue(hbar->value());
    mScrollAnim->setEndValue(target);
    mScrollAnim->start();
}

void UBToolOptionsBar::watchActiveScene()
{
    std::shared_ptr<UBGraphicsScene> scene = UBApplication::boardController->activeScene();

    if (scene)
    {
        connect(scene.get(), &QGraphicsScene::focusItemChanged, this, &UBToolOptionsBar::onTextBoxChanged, Qt::UniqueConnection);
        connect(scene.get(), &QGraphicsScene::selectionChanged, this, &UBToolOptionsBar::onTextBoxChanged, Qt::UniqueConnection);
    }
}

void UBToolOptionsBar::onTextBoxChanged()
{
    if (isVisible())
    {
        showTool(UBDrawingController::drawingController()->stylusTool());
    }
}

void UBToolOptionsBar::onStylusToolChanged(int tool)
{
    if (isVisible())
    {
        showTool(tool);
    }
}
