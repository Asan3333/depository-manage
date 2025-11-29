/**
 * 自定义导航栏交互效果
 * 增强用户体验和动画效果
 */

layui.define(['jquery'], function(exports) {
    var $ = layui.jquery;
    
    var customNav = {
        
        /**
         * 初始化自定义导航效果
         */
        init: function() {
            this.initMenuHover();
            this.initMenuClick();
            this.initSidebarToggle();
            this.initScrollEffect();
            this.initTooltips();
        },
        
        /**
         * 菜单悬停效果
         */
        initMenuHover: function() {
            // 菜单项悬停效果
            $('.layuimini-menu-left .layui-nav .layui-nav-item').hover(
                function() {
                    $(this).addClass('menu-hover');
                },
                function() {
                    $(this).removeClass('menu-hover');
                }
            );
            
            // 子菜单悬停效果
            $('.layuimini-menu-left .layui-nav .layui-nav-child dd').hover(
                function() {
                    $(this).addClass('submenu-hover');
                },
                function() {
                    $(this).removeClass('submenu-hover');
                }
            );
        },
        
        /**
         * 菜单点击效果
         */
        initMenuClick: function() {
            $('.layuimini-menu-left .layui-nav .layui-nav-item > a').on('click', function() {
                var $this = $(this);
                var $parent = $this.parent();
                
                // 添加点击动画
                $this.addClass('menu-clicked');
                setTimeout(function() {
                    $this.removeClass('menu-clicked');
                }, 200);
                
                // 如果有子菜单，添加展开/收起动画
                if ($parent.find('.layui-nav-child').length > 0) {
                    $parent.toggleClass('menu-expanding');
                    setTimeout(function() {
                        $parent.removeClass('menu-expanding');
                    }, 300);
                }
            });
        },
        
        /**
         * 侧边栏切换效果
         */
        initSidebarToggle: function() {
            var self = this;
            
            // 监听侧边栏切换按钮
            $('body').on('click', '[data-side-fold]', function() {
                var $body = $('.layui-layout-body');
                var isCollapsed = $body.hasClass('layuimini-mini');
                
                // 添加切换动画类
                $body.addClass('sidebar-transitioning');
                
                setTimeout(function() {
                    $body.removeClass('sidebar-transitioning');
                    
                    // 如果是收起状态，隐藏所有展开的子菜单
                    if (isCollapsed) {
                        $('.layui-nav-item.layui-nav-itemed').removeClass('layui-nav-itemed');
                    }
                }, 300);
                
                // 更新工具提示
                self.updateTooltips(!isCollapsed);
            });
        },
        
        /**
         * 滚动效果
         */
        initScrollEffect: function() {
            var $menuContainer = $('.layuimini-menu-left');
            var $header = $('.layui-header');
            
            // 菜单滚动时的阴影效果
            $menuContainer.on('scroll', function() {
                var scrollTop = $(this).scrollTop();
                
                if (scrollTop > 10) {
                    $menuContainer.addClass('menu-scrolled');
                } else {
                    $menuContainer.removeClass('menu-scrolled');
                }
            });
            
            // 头部滚动效果（如果需要）
            $(window).on('scroll', function() {
                var scrollTop = $(this).scrollTop();
                
                if (scrollTop > 0) {
                    $header.addClass('header-scrolled');
                } else {
                    $header.removeClass('header-scrolled');
                }
            });
        },
        
        /**
         * 工具提示
         */
        initTooltips: function() {
            this.updateTooltips(false);
        },
        
        /**
         * 更新工具提示
         */
        updateTooltips: function(isCollapsed) {
            var $menuItems = $('.layuimini-menu-left .layui-nav .layui-nav-item > a');
            
            if (isCollapsed) {
                // 侧边栏收起时显示工具提示
                $menuItems.each(function() {
                    var $this = $(this);
                    var title = $this.find('.layui-left-nav').text().trim();
                    if (title) {
                        $this.attr('title', title);
                        $this.attr('data-tooltip', title);
                    }
                });
            } else {
                // 侧边栏展开时移除工具提示
                $menuItems.removeAttr('title').removeAttr('data-tooltip');
            }
        },
        
        /**
         * 添加菜单项活跃状态动画
         */
        animateActiveMenu: function() {
            $('.layui-nav-tree .layui-this').each(function() {
                $(this).addClass('menu-active-animation');
                setTimeout(function() {
                    $(this).removeClass('menu-active-animation');
                }.bind(this), 600);
            });
        },
        
        /**
         * 平滑滚动到活跃菜单项
         */
        scrollToActiveMenu: function() {
            var $activeMenu = $('.layui-nav-tree .layui-this').first();
            var $menuContainer = $('.layuimini-menu-left');
            
            if ($activeMenu.length > 0) {
                var menuTop = $activeMenu.offset().top;
                var containerTop = $menuContainer.offset().top;
                var scrollTop = menuTop - containerTop - 100;
                
                $menuContainer.animate({
                    scrollTop: scrollTop
                }, 300);
            }
        }
    };
    
    // 页面加载完成后初始化
    $(document).ready(function() {
        customNav.init();
        
        // 延迟执行一些效果
        setTimeout(function() {
            customNav.animateActiveMenu();
            customNav.scrollToActiveMenu();
        }, 500);
    });
    
    // 导出模块
    exports('customNav', customNav);
});

// 添加自定义CSS动画类
var customStyles = `
<style>
.menu-hover {
    transform: translateX(3px) !important;
}

.submenu-hover {
    background-color: rgba(255,255,255,0.1) !important;
}

.menu-clicked {
    transform: scale(0.98) !important;
}

.menu-expanding {
    background-color: rgba(255,255,255,0.05) !important;
}

.sidebar-transitioning {
    pointer-events: none;
}

.menu-scrolled::before {
    content: '';
    position: absolute;
    top: 0;
    left: 0;
    right: 0;
    height: 10px;
    background: linear-gradient(to bottom, rgba(0,0,0,0.1), transparent);
    z-index: 10;
}

.header-scrolled {
    box-shadow: 0 2px 20px rgba(0,0,0,0.15) !important;
}

.menu-active-animation {
    animation: pulseActive 0.6s ease;
}

@keyframes pulseActive {
    0% { transform: scale(1); }
    50% { transform: scale(1.02); box-shadow: 0 4px 15px rgba(102, 126, 234, 0.4); }
    100% { transform: scale(1); }
}

/* 工具提示样式 */
[data-tooltip] {
    position: relative;
}

[data-tooltip]:hover::after {
    content: attr(data-tooltip);
    position: absolute;
    left: 100%;
    top: 50%;
    transform: translateY(-50%);
    background: rgba(0,0,0,0.8);
    color: white;
    padding: 5px 10px;
    border-radius: 4px;
    white-space: nowrap;
    z-index: 1000;
    margin-left: 10px;
    font-size: 12px;
    animation: tooltipFadeIn 0.2s ease;
}

@keyframes tooltipFadeIn {
    from { opacity: 0; transform: translateY(-50%) translateX(-5px); }
    to { opacity: 1; transform: translateY(-50%) translateX(0); }
}
</style>
`;

// 将样式添加到页面
if (typeof document !== 'undefined') {
    document.head.insertAdjacentHTML('beforeend', customStyles);
}
