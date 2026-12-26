public class DiscordAppender extends AppenderBase<ILoggingEvent> {

    @Override
    protected void append(ILoggingEvent eventObject) {

        // Missing HTTP webhook implementation

        if (eventObject.getLevel().levelInt == Level.ERROR_INT) {

            // TODO: Send webhook

        }
    }
}
