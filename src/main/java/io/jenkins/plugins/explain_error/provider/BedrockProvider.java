package io.jenkins.plugins.explain_error.provider;

import dev.langchain4j.model.bedrock.BedrockAnthropicChatModel;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.service.AiServices;
import edu.umd.cs.findbugs.annotations.CheckForNull;
import edu.umd.cs.findbugs.annotations.NonNull;
import hudson.Extension;
import hudson.Util;
import hudson.model.AutoCompletionCandidates;
import hudson.model.TaskListener;
import hudson.util.FormValidation;
import hudson.util.ListBoxModel;
import io.jenkins.plugins.explain_error.ExplanationException;
import java.time.Duration;
import java.util.logging.Level;
import java.util.logging.Logger;
import jenkins.model.Jenkins;
import org.jenkinsci.Symbol;
import org.kohsuke.stapler.DataBoundConstructor;
import org.kohsuke.stapler.QueryParameter;
import org.kohsuke.stapler.verb.GET;
import org.kohsuke.stapler.verb.POST;
import software.amazon.awssdk.regions.Region;

public class BedrockProvider extends BaseAIProvider {

    private static final Logger LOGGER = Logger.getLogger(BedrockProvider.class.getName());

    private String region;

    @DataBoundConstructor
    public BedrockProvider(String region, String model) {
        super(null, model);
        this.region = region;
    }

    public String getRegion() {
        return region;
    }

    @Override
    public Assistant createAssistant() {
        ChatModel model = BedrockAnthropicChatModel.builder()
                .region(Region.of(getRegion()))
                .modelId(getModel())
                .temperature(0.3f)
                .timeout(Duration.ofSeconds(180))
                .logRequests(LOGGER.isLoggable(Level.FINE))
                .logResponses(LOGGER.isLoggable(Level.FINE))
                .build();
        return AiServices.create(Assistant.class, model);
    }

    @Override
    public boolean isNotValid(@CheckForNull TaskListener listener) {
        if (listener != null) {
            if (Util.fixEmptyAndTrim(getRegion()) == null) {
                listener.getLogger().println("No region configured for AWS Bedrock.");
            } else if (Util.fixEmptyAndTrim(getModel()) == null) {
                listener.getLogger().println("No model configured for AWS Bedrock.");
            }
        }
        return Util.fixEmptyAndTrim(getRegion()) == null ||
                Util.fixEmptyAndTrim(getModel()) == null;
    }

    @Extension
    @Symbol("bedrock")
    public static class DescriptorImpl extends BaseProviderDescriptor {

        private static final String[] MODELS = new String[]{
                "anthropic.claude-3-5-haiku-20241022-v1:0",
                "anthropic.claude-sonnet-4-20250514-v1:0",
                "anthropic.claude-3-5-sonnet-20241022-v2:0",
                "anthropic.claude-3-opus-20240229-v1:0",
                "anthropic.claude-3-haiku-20240307-v1:0"
        };

        private static final String[][] REGIONS = new String[][]{
                {"us-east-1", "US East (N. Virginia)"},
                {"us-west-2", "US West (Oregon)"},
                {"eu-west-1", "Europe (Ireland)"},
                {"eu-central-1", "Europe (Frankfurt)"},
                {"ap-northeast-1", "Asia Pacific (Tokyo)"},
                {"ap-southeast-1", "Asia Pacific (Singapore)"},
                {"ap-southeast-2", "Asia Pacific (Sydney)"}
        };

        @NonNull
        @Override
        public String getDisplayName() {
            return "AWS Bedrock";
        }

        public String getDefaultModel() {
            return "anthropic.claude-3-5-haiku-20241022-v1:0";
        }

        public String getDefaultRegion() {
            return "us-east-1";
        }

        public ListBoxModel doFillRegionItems() {
            ListBoxModel items = new ListBoxModel();
            for (String[] region : REGIONS) {
                items.add(region[1], region[0]);
            }
            return items;
        }

        @GET
        @SuppressWarnings("lgtm[jenkins/no-permission-check]")
        public AutoCompletionCandidates doAutoCompleteModel(@QueryParameter String value) {
            AutoCompletionCandidates c = new AutoCompletionCandidates();
            for (String model : MODELS) {
                if (model.toLowerCase().startsWith(value.toLowerCase())) {
                    c.add(model);
                }
            }
            return c;
        }

        @POST
        public FormValidation doTestConfiguration(@QueryParameter("region") String region,
                                                  @QueryParameter("model") String model) throws ExplanationException {
            Jenkins.get().checkPermission(Jenkins.ADMINISTER);

            BedrockProvider provider = new BedrockProvider(region, model);
            try {
                provider.explainError("Send 'Configuration test successful' to me.", null);
                return FormValidation.ok("Configuration test successful! API connection is working properly.");
            } catch (ExplanationException e) {
                return FormValidation.error("Configuration test failed: " + e.getMessage(), e);
            }
        }
    }
}
