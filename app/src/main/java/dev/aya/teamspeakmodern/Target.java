package dev.aya.teamspeakmodern;

final class Target {
    static final String PACKAGE = "com.teamspeak.ts3client";
    static final long VERSION = 333;
    static final String ACTIVITY = PACKAGE + ".StartGUIFragment";
    static final String SETTINGS = PACKAGE + ".settings.h2";
    static final String FLOATING_BUTTON = PACKAGE + ".customs.FloatingButton";

    static final int MAIN = 0x7f0c0076; // layout/fragment_start_gui
    static final int BOOKMARKS = 0x7f0c0071; // layout/fragment_bookmark_list
    static final int BOOKMARK = 0x7f0c0054; // layout/entry_bookmarklist_item_bookmark
    static final int FOLDER = 0x7f0c0055; // layout/entry_bookmarklist_item_folder
    static final int BOOKMARK_SECTION = 0x7f0c006d; // layout/entry_synclist_rootitem
    static final int CONNECTION = 0x7f0c0041; // layout/dialog_fragment_connection_gui
    static final int SPACER_CENTER = 0x7f0c0068;
    static final int SPACER_LEFT = 0x7f0c0069;
    static final int SPACER_FILL = 0x7f0c006a;
    static final int SPACER_RIGHT = 0x7f0c006b;
    static final int SPACER_NAME = 0x7f0901b6;
    static final int SPACER_ARROW = 0x7f0901b5;
    static final int CHANNEL = 0x7f0c0056; // layout/entry_channel
    static final int CLIENT = 0x7f0c0059; // layout/entry_client
    static final int CHAT_LIST = 0x7f0c0072; // layout/fragment_chat_list
    static final int CHAT_LIST_ITEM = 0x7f0c0058; // layout/entry_chat_list
    static final int CHAT = 0x7f0c0039; // layout/dialog_fragment_chat_window
    static final int CHAT_MESSAGE = 0x7f0c0057; // layout/entry_chat

    static final int TOOLBAR = 0x7f09031a; // id/toolbar
    static final int ALERT_TITLE = 0x7f090069; // id/alertTitle
    static final int AUDIO_ROWS_FIRST = 0x7f09006f; // id/audiosettings_linear
    static final int AUDIO_ROWS_LAST = 0x7f090073; // id/audiosettings_linear5
    static final int AUDIO_SCROLL = 0x7f090079; // id/audiosettings_scroll
    static final int AUDIO_LABEL_FIRST = 0x7f09007c; // id/audiosettings_text_play
    static final int AUDIO_LABEL_LAST = 0x7f09007f; // id/audiosettings_text_recordstream
    static final int ALERT_BUTTONS = 0x7f0900b5; // id/buttonPanel
    static final int ALERT_CONTENT = 0x7f090181; // id/contentPanel
    static final int ALERT_CUSTOM = 0x7f09018a; // id/customPanel
    static final int CUSTOM_ALERT_CONTENT = 0x7f09018b; // id/custom_alert_container
    static final int CUSTOM_ALERT_BUTTONS = 0x7f09018c; // id/custom_alert_ll_buttons
    static final int CUSTOM_ALERT_TITLE = 0x7f09018d; // id/custom_alert_title
    static final int ALERT_CONTAINER = 0x7f090237; // id/parentPanel
    static final int ALERT_HEADER = 0x7f09031c; // id/topPanel
    static final int CHANNEL_DESCRIPTION = 0x7f0900ea; // id/channelinfo_description
    static final int LICENSE_PAGE = 0x7f090212; // id/license_webview
    static final int FRAGMENT_CONTAINER = 0x7f0902c6; // id/startgui_fragment_container
    static final int BOTTOM_BAR = 0x7f0900b1; // id/botmenu
    static final int BOOKMARK_LIST = 0x7f0900ae; // id/bookmarklist
    static final int SWIPE_REFRESH = 0x7f0902cd; // id/swipeRefreshLayout
    static final int BOOKMARK_CONTAINER = 0x7f09017f; // id/container
    static final int BOOKMARK_ICON = 0x7f09009c; // id/bookmark_icon
    static final int FOLDER_ICON = 0x7f0901ca; // id/folder_icon
    static final int BOOKMARK_LABEL = 0x7f090207; // id/label
    static final int ADD_BOOKMARK = 0x7f0901c6; // id/floatingButton1
    static final int ADD_FOLDER = 0x7f0901c7; // id/floatingButton2
    static final int CHANNEL_LIST = 0x7f0901bb; // id/expandableChannelView
    static final int CHANNEL_INDICATOR = 0x7f0901af; // id/entry_channel_indicator
    static final int CHANNEL_NAME = 0x7f0901b0; // id/entry_channel_name
    static final int CLIENT_NAME = 0x7f0901b3; // id/entry_client_name
    static final int VOICE_CHAT = 0x7f09021b; // id/menu_chat_float
    static final int SUBSCRIBE = 0x7f09021c; // id/menu_subscribe_float
    static final int MIC_MUTE = 0x7f090317; // id/toggleMicMute_float
    static final int PTT = 0x7f090318; // id/togglePTT_float
    static final int SOUND_MUTE = 0x7f090319; // id/toggleSoundMute_float

    static final int CHATS = 0x7f0900fe; // id/chat_list_rv
    static final int CHAT_TITLE = 0x7f0900fc; // id/chat_list_entry_traget
    static final int CHAT_LAST_MESSAGE = 0x7f0900fb; // id/chat_list_entry_lastmessage_stamp
    static final int CHAT_UNREAD = 0x7f0900fd; // id/chat_list_entry_unreadcount
    static final int CHAT_CLOSE = 0x7f0900fa; // id/chat_list_entry_close
    static final int CHAT_PARTNER = 0x7f09010b; // id/chat_window_partner
    static final int CHAT_COMPOSER = 0x7f090108; // id/chat_window_input
    static final int CHAT_INPUT = 0x7f09010a; // id/chat_window_message
    static final int CHAT_BOLD = 0x7f0900ff; // id/chat_window_bold
    static final int CHAT_ITALIC = 0x7f090109; // id/chat_window_italic
    static final int CHAT_UNDERLINE = 0x7f09010d; // id/chat_window_underline
    static final int CHAT_SEND = 0x7f090100; // id/chat_window_buttonsend
    static final int MESSAGE_BUBBLE = 0x7f090103; // id/chat_window_entry_content
    static final int MESSAGE_TEXT = 0x7f090105; // id/chat_window_entry_message
    static final int MESSAGE_TIME = 0x7f090106; // id/chat_window_entry_timestamp
    static final int MESSAGE_AUTHOR = 0x7f090107; // id/chat_window_entry_user

    static final int INCOMING = 0x7f080170; // drawable/message_l
    static final int SYSTEM_MESSAGE = 0x7f080171; // drawable/message_n
    static final int OUTGOING = 0x7f080172; // drawable/message_r
    static final int BOOKMARK_DRAG = 0x7f080064; // drawable/bookmark_light_gray
    static final int BOOKMARK_SWIPE = 0x7f080065; // drawable/bookmark_transparent_white
    static final int TRANSPARENT = 0x7f08018c; // drawable/transparent

    private Target() {}
}
